package com.t4kash.api.identity.service;

import com.t4kash.api.exception.InvalidCredentialsException;
import com.t4kash.api.marketplace.repository.UsuarioEstudianteRepository;
import com.t4kash.api.marketplace.repository.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Bloquea a una persona antes de mover su saldo: perfil estudiantil y despues cuenta, el mismo
 * orden que al aceptar un trabajo y al eliminar la cuenta. Lo que dependa de ella (retiros, cuenta
 * bancaria) se lee despues de este bloqueo.
 */
@Service
public class AccountLockService {
    private static final String ACTIVE_USER = "ACTIVO";

    private final UsuarioRepository userRepository;
    private final UsuarioEstudianteRepository studentRepository;

    public AccountLockService(UsuarioRepository userRepository, UsuarioEstudianteRepository studentRepository) {
        this.userRepository = userRepository;
        this.studentRepository = studentRepository;
    }

    /** Para lo que hace la propia persona: si la cuenta se elimino mientras esperaba, no sigue. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void lockActive(Integer userId) {
        if (!ACTIVE_USER.equalsIgnoreCase(lock(userId))) {
            throw new InvalidCredentialsException("Tu sesión ya no es válida.");
        }
    }

    /** Devuelve el estado de la cuenta, o null si no existe. */
    @Transactional(propagation = Propagation.MANDATORY)
    public String lock(Integer userId) {
        studentRepository.findByIdForUpdate(userId);
        return userRepository.lockAndGetState(userId).orElse(null);
    }
}
