package com.t4kash.api.finance.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import com.t4kash.api.exception.PaymentProviderException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PagaditoClientTest {
    private HttpServer server;
    private String checkoutUrl = "https://sandbox.pagadito.com/index.php?mod=login&token=abc123";
    private String statusValue = "{\"status\":\"COMPLETED\",\"reference\":\"REF-1\",\"date_trans\":\"2026-01-01\"}";

    @BeforeEach
    void startProvider() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", exchange -> {
            exchange.getRequestBody().readAllBytes();
            String action = exchange.getRequestHeaders().getFirst("SOAPAction");
            String json = switch (action.substring(action.indexOf('#') + 1)) {
                case "connect" -> "{\"code\":\"PG1001\",\"value\":\"conexion\"}";
                case "exec_trans" -> "{\"code\":\"PG1002\",\"value\":\"" + checkoutUrl + "\"}";
                default -> "{\"code\":\"PG1003\",\"value\":" + statusValue + "}";
            };
            byte[] body = ("<Envelope><return>" + json.replace("&", "&amp;") + "</return></Envelope>")
                    .getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void stopProvider() {
        server.stop(0);
    }

    @Test
    void checkoutReturnsTheTokenOfTheLink() {
        PagaditoClient.Checkout checkout = client(server.getAddress().getPort(), 5000)
                .checkout("T4KASH-1", new BigDecimal("110.00"), "Trabajo", "https://t4kash.test");

        assertEquals("abc123", checkout.transactionToken());
        assertEquals(checkoutUrl, checkout.url());
    }

    @Test
    void checkoutFailsWhenPagaditoDoesNotReturnAToken() {
        checkoutUrl = "https://sandbox.pagadito.com/index.php?mod=login";

        PaymentProviderException error = assertThrows(
                PaymentProviderException.class,
                () -> client(server.getAddress().getPort(), 5000)
                        .checkout("T4KASH-1", new BigDecimal("110.00"), "Trabajo", "https://t4kash.test")
        );

        assertTrue(error.getMessage().contains("identificador del pago"));
    }

    @Test
    void statusCarriesReferenceAndAmountOnlyWhenPagaditoSendsThem() {
        PagaditoClient client = client(server.getAddress().getPort(), 5000);
        PagaditoClient.TransactionStatus basic = client.getStatus("abc123");
        assertEquals("COMPLETED", basic.status());
        assertNull(basic.commerceReference());
        assertNull(basic.amount());
        assertNull(basic.currency());

        statusValue = "{\"status\":\"COMPLETED\",\"ern\":\"T4KASH-1\","
                + "\"amount\":{\"total\":\"110.00\",\"currency\":\"NIO\"}}";
        PagaditoClient.TransactionStatus detailed = client.getStatus("abc123");
        assertEquals("T4KASH-1", detailed.commerceReference());
        assertEquals(new BigDecimal("110.00"), detailed.amount());
        assertEquals("NIO", detailed.currency());
    }

    @Test
    void aSilentProviderDoesNotBlockForever() throws IOException {
        // Acepta la conexion (backlog del sistema) y nunca responde.
        try (ServerSocket silent = new ServerSocket(0, 5, InetAddress.getLoopbackAddress())) {
            PagaditoClient client = client(silent.getLocalPort(), 300);

            assertTimeoutPreemptively(Duration.ofSeconds(10), () -> assertThrows(
                    PaymentProviderException.class,
                    () -> client.getStatus("abc123")
            ));
        }
    }

    private PagaditoClient client(int port, int readTimeoutMillis) {
        return new PagaditoClient(
                RestClient.builder(),
                new ObjectMapper(),
                true,
                "http://" + InetAddress.getLoopbackAddress().getHostAddress() + ":" + port + "/",
                "uid",
                "wsk",
                Duration.ofSeconds(2),
                Duration.ofMillis(readTimeoutMillis)
        );
    }
}
