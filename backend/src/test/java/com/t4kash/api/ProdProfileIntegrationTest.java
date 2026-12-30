package com.t4kash.api;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.net.URI;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Comprueba lo que cambia con SPRING_PROFILES_ACTIVE=prod (Render). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("prod")
@Testcontainers(disabledWithoutDocker = true)
class ProdProfileIntegrationTest {
    @Container
    static final PostgreSQLContainer<?> POSTGRESQL =
            new PostgreSQLContainer<>("postgres:17-alpine")
                    .withDatabaseName("t4kash")
                    .withUsername("t4kash")
                    .withPassword("t4kash");

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRESQL::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRESQL::getUsername);
        registry.add("spring.datasource.password", POSTGRESQL::getPassword);
        registry.add("app.payouts.encryption-key", () -> "clave-de-produccion-de-prueba-0123456789");
    }

    @Autowired
    private MockMvc mockMvc;

    @Test
    void doesNotPublishTheApiDocumentation() throws Exception {
        mockMvc.perform(get("/api-docs")).andExpect(status().isNotFound());
        mockMvc.perform(get("/swagger-ui/index.html")).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/health")).andExpect(status().isOk());
    }

    @Test
    void encodedRoutesDoNotEscapeTheLimitByIp() throws Exception {
        for (int attempt = 0; attempt < 20; attempt++) {
            mockMvc.perform(encodedLogin()).andExpect(status().isUnauthorized());
        }
        mockMvc.perform(encodedLogin()).andExpect(status().isTooManyRequests());
        mockMvc.perform(post("/api/auth/login")).andExpect(status().isTooManyRequests());
    }

    private static MockHttpServletRequestBuilder encodedLogin() {
        return post(URI.create("/api/%61uth/login"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"correo\":\"nadie%d@example.com\",\"password\":\"Clave12345\"}"
                        .formatted(System.nanoTime()));
    }

    /** Render termina TLS en su proxy: al API le llega HTTP con X-Forwarded-Proto. */
    @Test
    void sendsHstsWhenTheProxyReceivedHttps() throws Exception {
        mockMvc.perform(get("/api/health").header("X-Forwarded-Proto", "https"))
                .andExpect(header().string("Strict-Transport-Security", Matchers.startsWith("max-age=31536000")));
        mockMvc.perform(get("/api/health"))
                .andExpect(header().doesNotExist("Strict-Transport-Security"));
    }

    @Test
    void doesNotAllowArbitraryBrowserOrigins() throws Exception {
        mockMvc.perform(options("/api/auth/me")
                        .header(HttpHeaders.ORIGIN, "https://evil.example")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET"))
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
    }
}
