package com.t4kash.api.marketplace.service;

import com.t4kash.api.config.ExternalHttpTimeouts;
import com.t4kash.api.exception.StorageOperationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.UriUtils;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
public class SupabaseStorageClient implements ObjectStorage {
    private static final Logger LOGGER = LoggerFactory.getLogger(SupabaseStorageClient.class);
    private static final String STORAGE_UNREACHABLE =
            "El servicio de archivos no respondió a tiempo. Intentá de nuevo.";

    private final String supabaseUrl;
    private final String secretKey;
    private final String bucketName;
    private final RestClient restClient;

    public SupabaseStorageClient(
            @Value("${app.storage.supabase-url:}") String supabaseUrl,
            @Value("${app.storage.secret-key:}") String secretKey,
            @Value("${app.storage.bucket:t4kash-attachments}") String bucketName,
            RestClient.Builder restClientBuilder,
            @Value("${app.http.connect-timeout:5000}") Duration connectTimeout,
            @Value("${app.storage.read-timeout:30000}") Duration readTimeout
    ) {
        this.supabaseUrl = stripTrailingSlash(supabaseUrl);
        this.secretKey = secretKey.trim();
        this.bucketName = bucketName.trim();
        this.restClient = restClientBuilder
                .requestFactory(ExternalHttpTimeouts.requestFactory(connectTimeout, readTimeout))
                .build();
    }

    @Override
    public String bucketName() {
        return bucketName;
    }

    @Override
    public void upload(String objectPath, String contentType, byte[] content) {
        ensureConfigured();
        try {
            restClient.post()
                    .uri(objectUri(objectPath, false))
                    .headers(this::addAuthenticationHeaders)
                    .header("x-upsert", "false")
                    .contentType(MediaType.parseMediaType(contentType))
                    .body(content)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientResponseException ex) {
            throw storageError("No se pudo subir el archivo a Supabase Storage.", ex);
        } catch (RestClientException ex) {
            throw new StorageOperationException(STORAGE_UNREACHABLE, ex);
        }
    }

    @Override
    public byte[] download(String objectPath) {
        ensureConfigured();
        try {
            byte[] content = restClient.get()
                    .uri(objectUri(objectPath, true))
                    .headers(this::addAuthenticationHeaders)
                    .retrieve()
                    .body(byte[].class);
            if (content == null) {
                throw new StorageOperationException("El archivo guardado está vacío.");
            }
            return content;
        } catch (RestClientResponseException ex) {
            throw storageError("No se pudo descargar el archivo de Supabase Storage.", ex);
        } catch (RestClientException ex) {
            throw new StorageOperationException(STORAGE_UNREACHABLE, ex);
        }
    }

    @Override
    public boolean delete(String objectPath) {
        if (!isConfigured()) {
            return false;
        }
        try {
            restClient.method(HttpMethod.DELETE)
                    .uri(URI.create(supabaseUrl + "/storage/v1/object/" + encode(bucketName)))
                    .headers(this::addAuthenticationHeaders)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("prefixes", List.of(objectPath)))
                    .retrieve()
                    .toBodilessEntity();
            return true;
        } catch (RuntimeException exception) {
            LOGGER.warn("No se pudo borrar un archivo de Supabase Storage: {}", exception.getMessage());
            return false;
        }
    }

    private URI objectUri(String objectPath, boolean authenticated) {
        String route = authenticated ? "/object/authenticated/" : "/object/";
        return URI.create(
                supabaseUrl + "/storage/v1" + route +
                        encode(bucketName) + "/" + encodePath(objectPath)
        );
    }

    private String encodePath(String path) {
        return Stream.of(path.split("/"))
                .map(this::encode)
                .collect(Collectors.joining("/"));
    }

    private String encode(String value) {
        return UriUtils.encodePathSegment(value, StandardCharsets.UTF_8);
    }

    private void ensureConfigured() {
        if (!isConfigured()) {
            throw new StorageOperationException(
                    "Supabase Storage no esta configurado en el backend."
            );
        }
    }

    private void addAuthenticationHeaders(HttpHeaders headers) {
        headers.set("apikey", secretKey);
        if (!secretKey.startsWith("sb_secret_")) {
            headers.setBearerAuth(secretKey);
        }
    }

    private boolean isConfigured() {
        return !supabaseUrl.isBlank() && !secretKey.isBlank() && !bucketName.isBlank();
    }

    private StorageOperationException storageError(
            String message,
            RestClientResponseException cause
    ) {
        String detail = cause.getResponseBodyAsString();
        if (detail == null || detail.isBlank()) {
            detail = "HTTP " + cause.getStatusCode().value();
        }
        return new StorageOperationException(message + " " + detail, cause);
    }

    private static String stripTrailingSlash(String value) {
        String result = value == null ? "" : value.trim();
        while (result.endsWith("/")) {
            result = result.substring(0, result.length() - 1);
        }
        return result;
    }
}
