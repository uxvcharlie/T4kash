package com.t4kash.api.marketplace.service;

public interface ObjectStorage {
    String bucketName();

    void upload(String objectPath, String contentType, byte[] content);

    byte[] download(String objectPath);

    /** Devuelve false si el archivo puede seguir ahi: no lanza, para que quien borra decida si reintenta. */
    boolean delete(String objectPath);
}
