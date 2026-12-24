package com.t4kash.api.identity.service;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DiditClientTest {
    private static final UUID ID = UUID.randomUUID();
    private HttpServer server;
    private String expiresAt;

    @BeforeEach
    void startProvider() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", exchange -> {
            byte[] body = """
                    {"session_id":"%s","workflow_id":"%s","status":"Approved","expires_at":"%s"}
                    """.formatted(ID, ID, expiresAt).getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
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

    /** El vencimiento se compara con LocalDateTime.now(): tiene que quedar en la zona del proceso. */
    @Test
    void expirationIsConvertedToTheZoneOfTheProcess() {
        LocalDateTime expected = LocalDateTime.ofInstant(
                Instant.parse("2027-01-01T06:00:00Z"), ZoneId.of("America/Managua")
        );

        expiresAt = "2027-01-01T06:00:00Z";
        assertEquals(expected, client().getDecision(ID).expiresAt());
        expiresAt = "2027-01-01T08:00:00+02:00";
        assertEquals(expected, client().getDecision(ID).expiresAt());
    }

    private DiditClient client() {
        return new DiditClient(
                "http://localhost:" + server.getAddress().getPort(),
                true,
                "clave",
                ID.toString(),
                "https://t4kash.test",
                Duration.ofSeconds(5),
                Duration.ofSeconds(5)
        );
    }
}
