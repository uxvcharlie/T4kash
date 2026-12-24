package com.t4kash.api.marketplace.service;

import com.t4kash.api.exception.StorageOperationException;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

class SupabaseStorageClientTest {
    @Test
    void aSilentStorageServiceFailsWithAClearError() throws IOException {
        try (ServerSocket silent = new ServerSocket(0, 5, InetAddress.getLoopbackAddress())) {
            SupabaseStorageClient client = new SupabaseStorageClient(
                    "http://" + InetAddress.getLoopbackAddress().getHostAddress() + ":" + silent.getLocalPort(),
                    "sb_secret_prueba",
                    "adjuntos",
                    RestClient.builder(),
                    Duration.ofSeconds(2),
                    Duration.ofMillis(300)
            );

            assertTimeoutPreemptively(Duration.ofSeconds(10), () -> {
                assertThrows(StorageOperationException.class, () -> client.download("a/b.pdf"));
                assertThrows(
                        StorageOperationException.class,
                        () -> client.upload("a/b.pdf", "application/pdf", new byte[] {1})
                );
            });
        }
    }
}
