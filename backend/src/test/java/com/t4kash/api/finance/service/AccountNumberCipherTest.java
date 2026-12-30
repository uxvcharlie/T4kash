package com.t4kash.api.finance.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AccountNumberCipherTest {
    private static final String KEY = "clave-de-prueba-numero-uno-0123456789";
    private static final String NEW_KEY = "clave-de-prueba-numero-dos-0123456789";
    private static final String NUMBER = "10020030040050";

    private final AccountNumberCipher cipher = new AccountNumberCipher(KEY, "", true);

    @Test
    void onlyTheKeyRecoversTheNumber() {
        String stored = cipher.encrypt(NUMBER, "cuenta-1");

        assertThat(cipher.decrypt(stored, "cuenta-1")).isEqualTo(NUMBER);
        assertThat(stored).doesNotContain(NUMBER).doesNotContain("0050");
        assertThatThrownBy(() -> new AccountNumberCipher(NEW_KEY, "", true).decrypt(stored, "cuenta-1"))
                .isInstanceOf(UnreadableAccountNumberException.class)
                .hasMessageNotContaining(stored);
    }

    /** Si no, dos personas con la misma cuenta se reconocerian en la base. */
    @Test
    void theSameNumberIsStoredDifferentlyEachTime() {
        assertThat(cipher.encrypt(NUMBER, "cuenta-1")).isNotEqualTo(cipher.encrypt(NUMBER, "cuenta-1"));
    }

    /** Quien solo puede escribir en la base no puede pasar su cuenta al retiro de otra persona. */
    @Test
    void aStoredNumberDoesNotWorkInAnotherRowNorIfItWasAltered() {
        String stored = cipher.encrypt(NUMBER, "cuenta-1");
        char last = stored.charAt(stored.length() - 1);
        String altered = stored.substring(0, stored.length() - 1) + (last == 'A' ? 'Q' : 'A');

        for (String[] attempt : new String[][]{
                {stored, "cuenta-2"}, {altered, "cuenta-1"}, {"v1.", "cuenta-1"}, {NUMBER, "cuenta-1"}
        }) {
            assertThatThrownBy(() -> cipher.decrypt(attempt[0], attempt[1]))
                    .as(attempt[0]).isInstanceOf(UnreadableAccountNumberException.class);
        }
    }

    @Test
    void afterChangingTheKeyThePreviousOneStillReadsAndTheNewOneWrites() {
        String old = cipher.encrypt(NUMBER, "cuenta-1");
        AccountNumberCipher rotated = new AccountNumberCipher(NEW_KEY, " otra-clave-vieja-de-prueba-0123456789, " + KEY, true);

        assertThat(rotated.decrypt(old, "cuenta-1")).isEqualTo(NUMBER);
        assertThat(rotated.usesCurrentKey(old)).isFalse();
        String renewed = rotated.encrypt(NUMBER, "cuenta-1");
        assertThat(rotated.usesCurrentKey(renewed)).isTrue();
        assertThat(new AccountNumberCipher(NEW_KEY, "", true).decrypt(renewed, "cuenta-1")).isEqualTo(NUMBER);
    }

    @Test
    void productionDoesNotStartWithoutARealKey() {
        for (String key : new String[]{"", "corta"}) {
            assertThatThrownBy(() -> new AccountNumberCipher(key, "", true))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("APP_PAYOUTS_ENCRYPTION_KEY");
        }
        AccountNumberCipher local = new AccountNumberCipher("", "", false);
        assertThat(local.decrypt(local.encrypt(NUMBER, "cuenta-1"), "cuenta-1")).isEqualTo(NUMBER);
    }
}
