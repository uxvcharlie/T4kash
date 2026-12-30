package com.t4kash.api.finance.service;

import com.t4kash.api.finance.entity.MetodoCobro;
import com.t4kash.api.finance.repository.MetodoCobroRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.regex.Pattern;

/**
 * Deja todos los numeros de cuenta cifrados con la clave vigente: los que se guardaron antes de
 * cifrar y los de una clave anterior. Corre antes de que el API atienda peticiones.
 */
@Component
public class AccountNumberKeyRotation implements SmartInitializingSingleton {
    private static final Logger LOGGER = LoggerFactory.getLogger(AccountNumberKeyRotation.class);
    private static final Pattern PLAIN_NUMBER = Pattern.compile("[0-9]{6,20}");

    private final MetodoCobroRepository accountRepository;
    private final AccountNumberCipher cipher;

    public AccountNumberKeyRotation(MetodoCobroRepository accountRepository, AccountNumberCipher cipher) {
        this.accountRepository = accountRepository;
        this.cipher = cipher;
    }

    @Override
    public void afterSingletonsInstantiated() {
        if (cipher.isTemporary()) {
            return;
        }
        List<MetodoCobro> outdated = accountRepository.findNotEncryptedWith(cipher.currentPrefix());
        int renewed = 0;
        int unreadable = 0;
        for (MetodoCobro account : outdated) {
            try {
                String stored = account.getNumeroCuenta();
                String context = account.contextoDeCifrado();
                String number = PLAIN_NUMBER.matcher(stored).matches() ? stored : cipher.decrypt(stored, context);
                // Solo si nadie la cambio mientras tanto: la version anterior puede seguir atendiendo.
                renewed += accountRepository.replaceNumber(
                        account.getIdMetodoCobro(), stored, cipher.encrypt(number, context)
                );
            } catch (UnreadableAccountNumberException exception) {
                unreadable++;
            }
        }
        if (renewed > 0) {
            LOGGER.info("Numeros de cuenta cifrados con la clave vigente: {}", renewed);
        }
        if (unreadable > 0) {
            LOGGER.error("Hay {} numero(s) de cuenta que no se pueden leer: falta su clave en "
                    + "APP_PAYOUTS_ENCRYPTION_PREVIOUS_KEYS.", unreadable);
        }
    }
}
