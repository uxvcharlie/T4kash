package com.t4kash.api.finance.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Map;

/**
 * Cifra el numero de cuenta con AES-256-GCM y una clave que no esta en la base
 * ({@code APP_PAYOUTS_ENCRYPTION_KEY}): una copia de la base no alcanza para leerlo.
 *
 * <p>Se guarda {@code v1.<clave usada>.<datos>}. El contexto identifica a la fila y se comprueba al
 * leer, asi un numero cifrado no sirve copiado en la cuenta de otra persona.
 */
@Component
public class AccountNumberCipher {
    private static final Logger LOGGER = LoggerFactory.getLogger(AccountNumberCipher.class);
    private static final String VERSION = "v1";
    private static final String ALGORITHM = "AES/GCM/NoPadding";
    private static final int MIN_SECRET_LENGTH = 32;
    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;

    private final Map<String, SecretKey> keys = new HashMap<>();
    private final String currentKeyId;
    private final boolean temporary;
    private final SecureRandom random = new SecureRandom();

    public AccountNumberCipher(
            @Value("${app.payouts.encryption-key:}") String currentSecret,
            @Value("${app.payouts.encryption-previous-keys:}") String previousSecrets,
            @Value("${app.payouts.encryption-key-required:false}") boolean required
    ) {
        boolean usable = currentSecret.trim().length() >= MIN_SECRET_LENGTH;
        if (!usable && required) {
            throw new IllegalStateException(
                    "Falta APP_PAYOUTS_ENCRYPTION_KEY, o tiene menos de " + MIN_SECRET_LENGTH
                            + " caracteres: sin ella no se pueden guardar cuentas bancarias."
            );
        }
        this.temporary = !usable;
        if (temporary) {
            LOGGER.warn("APP_PAYOUTS_ENCRYPTION_KEY no esta configurada: se usa una clave temporal y las "
                    + "cuentas bancarias que se guarden ahora no se van a poder leer despues de reiniciar.");
        }
        Arrays.stream(previousSecrets.split(","))
                .map(String::trim)
                .filter(secret -> !secret.isEmpty())
                .forEach(this::addKey);
        this.currentKeyId = addKey(temporary ? randomSecret() : currentSecret.trim());
    }

    public String encrypt(String number, String context) {
        byte[] iv = new byte[IV_BYTES];
        random.nextBytes(iv);
        try {
            byte[] encrypted = cipher(Cipher.ENCRYPT_MODE, keys.get(currentKeyId), iv, context)
                    .doFinal(number.getBytes(StandardCharsets.UTF_8));
            byte[] data = ByteBuffer.allocate(iv.length + encrypted.length).put(iv).put(encrypted).array();
            return currentPrefix() + Base64.getUrlEncoder().withoutPadding().encodeToString(data);
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("No se pudo cifrar el numero de cuenta.", exception);
        }
    }

    public String decrypt(String stored, String context) {
        String[] parts = stored == null ? new String[0] : stored.split("\\.");
        SecretKey key = parts.length == 3 && VERSION.equals(parts[0]) ? keys.get(parts[1]) : null;
        if (key == null) {
            throw new UnreadableAccountNumberException();
        }
        try {
            byte[] data = Base64.getUrlDecoder().decode(parts[2]);
            byte[] iv = Arrays.copyOf(data, IV_BYTES);
            byte[] number = cipher(Cipher.DECRYPT_MODE, key, iv, context)
                    .doFinal(data, IV_BYTES, data.length - IV_BYTES);
            return new String(number, StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IllegalArgumentException exception) {
            throw new UnreadableAccountNumberException();
        }
    }

    public boolean usesCurrentKey(String stored) {
        return stored.startsWith(currentPrefix());
    }

    /** Con esto empieza todo lo cifrado con la clave vigente. */
    String currentPrefix() {
        return VERSION + "." + currentKeyId + ".";
    }

    /** Sin clave configurada (desarrollo local) lo cifrado se pierde al reiniciar. */
    boolean isTemporary() {
        return temporary;
    }

    private Cipher cipher(int mode, SecretKey key, byte[] iv, String context) throws GeneralSecurityException {
        Cipher cipher = Cipher.getInstance(ALGORITHM);
        cipher.init(mode, key, new GCMParameterSpec(TAG_BITS, iv));
        cipher.updateAAD(context.getBytes(StandardCharsets.UTF_8));
        return cipher;
    }

    /** El identificador se guarda a la vista, asi que se deriva aparte y no revela nada de la clave. */
    private String addKey(String secret) {
        String id = HexFormat.of().formatHex(derive(secret, "numero_cuenta/id"), 0, 4);
        keys.put(id, new SecretKeySpec(derive(secret, "numero_cuenta/clave"), "AES"));
        return id;
    }

    private static byte[] derive(String secret, String purpose) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return mac.doFinal(purpose.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("HMAC-SHA256 no esta disponible.", exception);
        }
    }

    private String randomSecret() {
        byte[] secret = new byte[32];
        random.nextBytes(secret);
        return HexFormat.of().formatHex(secret);
    }
}
