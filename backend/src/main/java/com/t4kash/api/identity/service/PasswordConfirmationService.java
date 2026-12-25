package com.t4kash.api.identity.service;

import com.t4kash.api.exception.InvalidCredentialsException;
import com.t4kash.api.marketplace.entity.Usuario;
import com.t4kash.api.marketplace.repository.UsuarioRepository;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/** Vuelve a pedir la contraseña antes de algo que una sesion robada no deberia poder hacer. */
@Service
public class PasswordConfirmationService {
    private final UsuarioRepository usuarioRepository;
    private final LoginSecurityService loginSecurityService;
    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(12);

    public PasswordConfirmationService(
            UsuarioRepository usuarioRepository,
            LoginSecurityService loginSecurityService
    ) {
        this.usuarioRepository = usuarioRepository;
        this.loginSecurityService = loginSecurityService;
    }

    /**
     * Con el mismo limite de intentos que el inicio de sesion: si no, una sesion robada serviria
     * para adivinar la clave. Va antes de los bloqueos porque el intento fallido se guarda en
     * otra transaccion que referencia a la misma cuenta.
     */
    public void require(Integer userId, String password, String failureReason, String ipAddress, String userAgent) {
        Usuario user = usuarioRepository.findById(userId)
                .orElseThrow(() -> new InvalidCredentialsException("Tu sesión ya no es válida."));
        loginSecurityService.requireAvailable(user.getCorreo(), ipAddress);
        if (!passwordEncoder.matches(password, user.getPasswordHash())) {
            loginSecurityService.recordFailure(userId, user.getCorreo(), failureReason, ipAddress, userAgent);
            throw new IllegalArgumentException("La contraseña no es correcta.");
        }
    }
}
