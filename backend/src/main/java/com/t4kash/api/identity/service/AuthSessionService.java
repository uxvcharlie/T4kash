package com.t4kash.api.identity.service;

import com.t4kash.api.exception.InvalidCredentialsException;
import com.t4kash.api.exception.ResourceNotFoundException;
import com.t4kash.api.identity.dto.AuthResponse;
import com.t4kash.api.identity.dto.AuthenticatedUserResponse;
import com.t4kash.api.identity.entity.SesionUsuario;
import com.t4kash.api.identity.entity.Universidad;
import com.t4kash.api.identity.repository.CarreraRepository;
import com.t4kash.api.identity.repository.SesionUsuarioRepository;
import com.t4kash.api.identity.repository.UniversidadRepository;
import com.t4kash.api.identity.repository.UsuarioRolRepository;
import com.t4kash.api.marketplace.entity.Usuario;
import com.t4kash.api.marketplace.entity.UsuarioEstudiante;
import com.t4kash.api.marketplace.repository.UsuarioEstudianteRepository;
import com.t4kash.api.marketplace.repository.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Centraliza el ciclo de vida de las sesiones: emite tokens, identifica al
 * usuario mediante un token bearer y cierra sesiones. RegistrationService y
 * LoginService crean la sesion al verificar al usuario, mientras que
 * AuthenticatedUserService consulta al usuario en cada solicitud protegida.
 */
@Service
public class AuthSessionService {
    private static final String ACTIVE_USER = "ACTIVO";
    private static final String ACTIVE_SESSION = "ACTIVA";
    private static final String ADMIN_ROLE = "ADMIN";
    private static final int SESSION_DAYS = 7;

    private final UsuarioRepository usuarioRepository;
    private final UsuarioEstudianteRepository estudianteRepository;
    private final UsuarioRolRepository usuarioRolRepository;
    private final SesionUsuarioRepository sesionRepository;
    private final UniversidadRepository universidadRepository;
    private final CarreraRepository carreraRepository;
    private final SessionTokenService tokenService;
    private final AdminEmailPolicyService adminEmailPolicyService;

    public AuthSessionService(
            UsuarioRepository usuarioRepository,
            UsuarioEstudianteRepository estudianteRepository,
            UsuarioRolRepository usuarioRolRepository,
            SesionUsuarioRepository sesionRepository,
            UniversidadRepository universidadRepository,
            CarreraRepository carreraRepository,
            SessionTokenService tokenService,
            AdminEmailPolicyService adminEmailPolicyService
    ) {
        this.usuarioRepository = usuarioRepository;
        this.estudianteRepository = estudianteRepository;
        this.usuarioRolRepository = usuarioRolRepository;
        this.sesionRepository = sesionRepository;
        this.universidadRepository = universidadRepository;
        this.carreraRepository = carreraRepository;
        this.tokenService = tokenService;
        this.adminEmailPolicyService = adminEmailPolicyService;
    }

    public AuthResponse createSession(
            Usuario usuario,
            String ipOrigen,
            String userAgent
    ) {
        assignConfiguredAdminRole(usuario);
        String rawToken = tokenService.generateToken();
        LocalDateTime now = now();

        SesionUsuario sesion = new SesionUsuario();
        sesion.setIdUsuario(usuario.getIdUsuario());
        sesion.setTokenHash(tokenService.hash(rawToken));
        sesion.setIpOrigen(limit(ipOrigen, 45));
        sesion.setUserAgent(limit(userAgent, 500));
        sesion.setFechaInicio(now);
        sesion.setFechaExpiracion(now.plusDays(SESSION_DAYS));
        sesion.setEstadoSesion(ACTIVE_SESSION);
        sesionRepository.save(sesion);

        return new AuthResponse(
                rawToken,
                sesion.getFechaExpiracion(),
                toUserResponse(usuario)
        );
    }

    @Transactional
    public AuthenticatedUserResponse getCurrentUser(String rawToken) {
        SesionUsuario sesion = requireActiveSession(rawToken);
        Usuario usuario = usuarioRepository.findById(sesion.getIdUsuario())
                .orElseThrow(() -> new InvalidCredentialsException(
                        "La cuenta de la sesión ya no existe."
                ));
        if (!ACTIVE_USER.equalsIgnoreCase(usuario.getEstadoUsuario())) {
            throw new InvalidCredentialsException("La cuenta no está activa.");
        }
        return toUserResponse(usuario);
    }

    @Transactional
    public void logout(String rawToken) {
        SesionUsuario sesion = requireActiveSession(rawToken);
        sesion.setEstadoSesion("CERRADA");
        sesion.setFechaCierre(now());
        sesionRepository.save(sesion);
        forgetDevice(sesion.getIdUsuario());
    }

    /** El telefono deja de recibir las notificaciones de la cuenta que salio. */
    private void forgetDevice(Integer userId) {
        usuarioRepository.findById(userId).ifPresent(usuario -> {
            usuario.setFcmToken(null);
            usuarioRepository.save(usuario);
        });
    }

    public void closeActiveSessions(Integer userId, LocalDateTime now) {
        sesionRepository.findAllByIdUsuarioAndEstadoSesion(userId, ACTIVE_SESSION)
                .forEach(session -> {
                    session.setEstadoSesion("CERRADA");
                    session.setFechaCierre(now);
                    sesionRepository.save(session);
                });
        forgetDevice(userId);
    }

    /**
     * El rol ADMIN sale solo de APP_AUTH_ADMIN_EMAILS: al iniciar sesion se
     * agrega o se quita segun la lista vigente.
     */
    private void assignConfiguredAdminRole(Usuario usuario) {
        if (adminEmailPolicyService.isAdmin(usuario.getCorreo())) {
            usuarioRolRepository.assignRole(usuario.getIdUsuario(), ADMIN_ROLE);
        } else {
            usuarioRolRepository.removeRole(usuario.getIdUsuario(), ADMIN_ROLE);
        }
    }

    /**
     * Quita ADMIN si el correo ya no esta en la lista, para que el cambio
     * valga desde la siguiente peticion y no recien al volver a iniciar sesion.
     */
    private List<String> effectiveRoles(Usuario usuario) {
        List<String> roles = usuarioRolRepository.findRoleNames(usuario.getIdUsuario());
        if (adminEmailPolicyService.isAdmin(usuario.getCorreo())) {
            return roles;
        }
        return roles.stream()
                .filter(role -> !ADMIN_ROLE.equalsIgnoreCase(role))
                .toList();
    }

    private SesionUsuario requireActiveSession(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new InvalidCredentialsException("Tenés que iniciar sesión.");
        }

        SesionUsuario sesion = sesionRepository
                .findByTokenHashAndEstadoSesion(tokenService.hash(rawToken), ACTIVE_SESSION)
                .orElseThrow(() -> new InvalidCredentialsException(
                        "Tu sesión ya no es válida."
                ));

        if (!sesion.getFechaExpiracion().isAfter(LocalDateTime.now())) {
            sesion.setEstadoSesion("EXPIRADA");
            sesion.setFechaCierre(now());
            sesionRepository.save(sesion);
            throw new InvalidCredentialsException("Tu sesión venció. Iniciá sesión de nuevo.");
        }
        return sesion;
    }

    private AuthenticatedUserResponse toUserResponse(Usuario usuario) {
        String universityName = usuario.getIdUniversidad() == null
                ? null
                : universidadRepository.findById(usuario.getIdUniversidad())
                .map(Universidad::getNombreUniversidad)
                .orElse(null);
        UsuarioEstudiante student = estudianteRepository
                .findById(usuario.getIdUsuario())
                .orElse(null);
        Integer careerId = student == null ? null : student.getIdCarrera();
        String careerName = careerId == null
                ? null
                : carreraRepository.findById(careerId)
                .map(career -> career.getNombreCarrera())
                .orElse(null);
        return new AuthenticatedUserResponse(
                usuario.getIdUsuario(),
                usuario.getNombreUsuario(),
                usuario.getNombre(),
                usuario.getApellido(),
                usuario.getCorreo(),
                usuario.getIdUniversidad(),
                universityName,
                careerId,
                careerName,
                usuario.getEstadoUsuario(),
                effectiveRoles(usuario)
        );
    }

    private LocalDateTime now() {
        return LocalDateTime.now().truncatedTo(ChronoUnit.MICROS);
    }

    private String limit(String value, int maxLength) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }

    /**
     * Guarda el token FCM de la cuenta autenticada. El id debe venir siempre de
     * la sesion, nunca del cliente.
     */
    @Transactional
    public void actualizarTokenFirebase(Integer idUsuario, String token) {
        Usuario usuario = usuarioRepository.findByIdForUpdate(idUsuario)
                .filter(cuenta -> ACTIVE_USER.equalsIgnoreCase(cuenta.getEstadoUsuario()))
                .orElseThrow(() -> new ResourceNotFoundException("La cuenta de la sesión ya no existe."));

        String normalized = token == null ? null : token.trim();
        if (normalized != null && !normalized.isEmpty()) {
            usuarioRepository.lockFcmToken(normalized);
            usuarioRepository.releaseFcmTokenFromOtherUsers(normalized, idUsuario);
        }
        usuario.setFcmToken(normalized == null || normalized.isEmpty() ? null : normalized);
        usuarioRepository.save(usuario);
    }
}
