package com.t4kash.api.config;

import org.springframework.boot.http.client.ClientHttpRequestFactoryBuilder;
import org.springframework.boot.http.client.ClientHttpRequestFactorySettings;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.http.client.HttpComponentsClientHttpRequestFactory;

import java.time.Duration;

/** Tiempos maximos para las llamadas a servicios externos; sin ellos una espera no termina nunca. */
public final class ExternalHttpTimeouts {
    private ExternalHttpTimeouts() {
    }

    public static ClientHttpRequestFactory requestFactory(Duration connect, Duration read) {
        ClientHttpRequestFactory factory = ClientHttpRequestFactoryBuilder.detect().build(
                ClientHttpRequestFactorySettings.defaults().withTimeouts(connect, read)
        );
        if (factory instanceof HttpComponentsClientHttpRequestFactory httpComponents) {
            // Espera por una conexion libre del pool HTTP: por defecto son 3 minutos.
            httpComponents.setConnectionRequestTimeout(connect);
        }
        return factory;
    }
}
