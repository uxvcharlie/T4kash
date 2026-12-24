package com.t4kash.api.identity.service;

import com.t4kash.api.exception.InvalidCredentialsException;
import com.t4kash.api.exception.ResourceConflictException;
import com.t4kash.api.marketplace.entity.Usuario;
import com.t4kash.api.marketplace.repository.UsuarioRepository;
import com.t4kash.api.marketplace.service.PersonalFileCleaner;
import com.t4kash.api.moderation.service.AuditService;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.Map;

/**
 * Elimina una cuenta: borra o anonimiza los datos personales y conserva la fila, porque los
 * pagos, trabajos y calificaciones de otras personas la referencian.
 *
 * <p>Se escribe en SQL y no con entidades porque toca una veintena de tablas, varias sin entidad,
 * y casi todo son borrados por usuario.
 */
@Service
public class AccountDeletionService {
    private static final String ACTIVE_USER = "ACTIVO";
    private static final String DELETED_TEXT = "Contenido eliminado";

    private final UsuarioRepository usuarioRepository;
    private final LoginSecurityService loginSecurityService;
    private final AuditService auditService;
    private final PersonalFileCleaner fileCleaner;
    private final NamedParameterJdbcTemplate jdbc;
    private final TransactionTemplate transaction;
    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(12);

    public AccountDeletionService(
            UsuarioRepository usuarioRepository,
            LoginSecurityService loginSecurityService,
            AuditService auditService,
            PersonalFileCleaner fileCleaner,
            NamedParameterJdbcTemplate jdbc,
            TransactionTemplate transaction
    ) {
        this.usuarioRepository = usuarioRepository;
        this.loginSecurityService = loginSecurityService;
        this.auditService = auditService;
        this.fileCleaner = fileCleaner;
        this.jdbc = jdbc;
        this.transaction = transaction;
    }

    public void delete(Integer userId, String password, String ipAddress, String userAgent) {
        requirePassword(userId, password, ipAddress, userAgent);
        List<Integer> files = transaction.execute(status -> {
            lock(userId);
            requireNothingPending(userId);
            List<Integer> personalFiles = markPersonalFiles(userId);
            closeOpenOffers(userId);
            deletePersonalRecords(userId);
            anonymize(userId);
            auditService.record(userId, "ELIMINAR_CUENTA", "usuarios", userId, null, null, null, null);
            return personalFiles;
        });
        // Fuera de la transaccion: Storage puede tardar y no debe retener los bloqueos. Lo que
        // no se pueda borrar ahora lo reintenta MaintenanceJobs.
        fileCleaner.deleteNow(files);
    }

    /**
     * Con el mismo limite de intentos que el inicio de sesion: si no, una sesion robada serviria
     * para adivinar la clave. Va antes de los bloqueos porque el intento fallido se guarda en
     * otra transaccion que referencia a la misma cuenta.
     */
    private void requirePassword(Integer userId, String password, String ipAddress, String userAgent) {
        Usuario user = usuarioRepository.findById(userId).orElseThrow(this::sessionEnded);
        loginSecurityService.requireAvailable(user.getCorreo(), ipAddress);
        if (!passwordEncoder.matches(password, user.getPasswordHash())) {
            loginSecurityService.recordFailure(
                    userId, user.getCorreo(), "CLAVE_INVALIDA_AL_ELIMINAR", ipAddress, userAgent
            );
            throw new IllegalArgumentException("La contraseña no es correcta.");
        }
    }

    /**
     * Mismo orden que al tomar una tarea o aceptar una postulacion (tarea, estudiante), y la
     * cuenta al final. Asi ese acuerdo termina antes, y se ve abajo como trabajo sin terminar,
     * o espera y encuentra la oferta ya cerrada.
     */
    private void lock(Integer userId) {
        Map<String, Integer> user = Map.of("id", userId);
        jdbc.queryForList("""
                SELECT id_tarea FROM tareas
                WHERE id_cliente = :id AND estado_tarea IN ('PUBLICADA', 'CERRADA')
                ORDER BY id_tarea FOR UPDATE
                """, user);
        jdbc.queryForList("SELECT 1 FROM usuarios_estudiantes WHERE id_usuario = :id FOR UPDATE", user);
        String state = jdbc.queryForList(
                "SELECT estado_usuario FROM usuarios WHERE id_usuario = :id FOR UPDATE", user, String.class
        ).stream().findFirst().orElseThrow(this::sessionEnded);
        if (!ACTIVE_USER.equalsIgnoreCase(state)) {
            throw sessionEnded();
        }
    }

    private void requireNothingPending(Integer userId) {
        requireNone(userId, """
                SELECT EXISTS (
                    SELECT 1 FROM trabajos_asignados trabajo
                    JOIN tareas tarea ON tarea.id_tarea = trabajo.id_tarea
                    WHERE (trabajo.id_estudiante = :id OR tarea.id_cliente = :id)
                      AND trabajo.estado_trabajo NOT IN ('FINALIZADO', 'CANCELADO', 'CANCELADO_DISPUTA')
                )
                """, "Todavía tenés trabajos sin terminar. Terminalos o cancelalos antes de eliminar tu cuenta.");
        requireNone(userId, """
                SELECT EXISTS (
                    SELECT 1 FROM disputas_pago disputa
                    JOIN pagos pago ON pago.id_pago = disputa.id_pago
                    WHERE (pago.id_cliente = :id OR pago.id_estudiante = :id)
                      AND disputa.estado_disputa IN (
                          'ABIERTA', 'NEGOCIACION', 'ESPERANDO_EVIDENCIA', 'EN_REVISION'
                      )
                )
                """, "Tenés una disputa abierta. Vas a poder eliminar tu cuenta cuando se resuelva.");
        requireNone(userId, """
                SELECT EXISTS (
                    SELECT 1 FROM reembolsos_pago reembolso
                    JOIN pagos pago ON pago.id_pago = reembolso.id_pago
                    WHERE pago.id_cliente = :id AND reembolso.estado_reembolso = 'PENDIENTE'
                )
                """, "Tenés un reembolso pendiente. Vas a poder eliminar tu cuenta cuando lo recibás.");
        requireNone(userId, """
                SELECT EXISTS (
                    SELECT 1 FROM pagos
                    WHERE (id_cliente = :id OR id_estudiante = :id)
                      AND estado_pago IN ('FONDOS_RETENIDOS', 'EN_DISPUTA')
                )
                """, "Tenés un pago sin liberar. Vas a poder eliminar tu cuenta cuando se resuelva.");
        requireNone(userId, """
                SELECT EXISTS (
                    SELECT 1 FROM pagos
                    WHERE id_estudiante = :id AND estado_pago = 'PAGO_LIBERADO' AND monto_estudiante > 0
                )
                """, "Tenés saldo disponible en tu billetera y todavía no se puede retirar. "
                + "Vas a poder eliminar tu cuenta cuando no te quede saldo.");
    }

    private void requireNone(Integer userId, String query, String message) {
        if (Boolean.TRUE.equals(jdbc.queryForObject(query, Map.of("id", userId), Boolean.class))) {
            throw new ResourceConflictException(message);
        }
    }

    /**
     * Los documentos de la verificacion estudiantil y los de tareas que nadie llego a tomar. Los
     * de un trabajo hecho se quedan: tambien son la constancia de la otra persona.
     */
    private List<Integer> markPersonalFiles(Integer userId) {
        return jdbc.queryForList("""
                UPDATE archivos_adjuntos
                SET estado_archivo = 'POR_BORRAR', nombre_original = 'eliminado'
                WHERE estado_archivo = 'ACTIVO'
                  AND (
                      id_verificacion IN (
                          SELECT id_verificacion FROM verificaciones_usuario WHERE id_usuario = :id
                      )
                      OR id_tarea IN (
                          SELECT tarea.id_tarea FROM tareas tarea
                          WHERE tarea.id_cliente = :id
                            AND NOT EXISTS (
                                SELECT 1 FROM trabajos_asignados trabajo
                                WHERE trabajo.id_tarea = tarea.id_tarea
                            )
                      )
                  )
                RETURNING id_archivo
                """, Map.of("id", userId), Integer.class);
    }

    private void closeOpenOffers(Integer userId) {
        run(userId, """
                UPDATE postulaciones SET estado_postulacion = 'CANCELADA_TAREA'
                WHERE estado_postulacion = 'PENDIENTE'
                  AND id_tarea IN (SELECT id_tarea FROM tareas WHERE id_cliente = :id)
                """);
        run(userId, """
                UPDATE tareas SET estado_tarea = 'CANCELADA'
                WHERE id_cliente = :id AND estado_tarea IN ('PUBLICADA', 'CERRADA')
                """);
        // Donde vive o recibe a la gente.
        run(userId, """
                UPDATE tareas SET direccion_referencia = NULL, latitud = NULL, longitud = NULL
                WHERE id_cliente = :id
                """);
        run(userId, """
                UPDATE postulaciones SET estado_postulacion = 'RETIRADA'
                WHERE id_estudiante = :id AND estado_postulacion = 'PENDIENTE'
                """);
        run(userId, "UPDATE postulaciones SET mensaje = NULL WHERE id_estudiante = :id");
    }

    private void deletePersonalRecords(Integer userId) {
        // Sin la fila, un aviso atrasado de Didit no puede volver a guardar la huella del documento.
        run(userId, """
                DELETE FROM eventos_webhook_identidad
                WHERE id_verificacion_identidad IN (
                    SELECT id_verificacion_identidad FROM verificaciones_identidad WHERE id_usuario = :id
                )
                """);
        for (String table : List.of(
                "verificaciones_identidad",
                "sesiones_usuario",
                "tokens_recuperacion_password",
                "historial_nombres_usuario",
                "notificaciones",
                "portafolio",
                "usuarios_habilidades",
                "publicaciones_guardadas",
                "publicaciones_ocultas",
                "reacciones_publicacion",
                "usuario_roles"
        )) {
            run(userId, "DELETE FROM " + table + " WHERE id_usuario = :id");
        }
        run(userId, """
                DELETE FROM intentos_login
                WHERE id_usuario = :id
                   OR upper(correo) = (SELECT upper(correo) FROM usuarios WHERE id_usuario = :id)
                """);
        run(userId, """
                DELETE FROM conexiones_usuarios
                WHERE id_usuario_solicitante = :id OR id_usuario_receptor = :id
                """);
        run(userId, """
                DELETE FROM bloqueos_usuarios
                WHERE id_usuario_bloquea = :id OR id_usuario_bloqueado = :id
                """);
        run(userId, """
                UPDATE auditoria_sistema SET ip_origen = NULL, user_agent = NULL WHERE id_usuario = :id
                """);
    }

    private void anonymize(Integer userId) {
        run(userId, """
                UPDATE verificaciones_usuario
                SET correo_institucional = 'eliminado', codigo_verificacion = NULL,
                    observacion = NULL, estado_verificacion = 'ELIMINADA'
                WHERE id_usuario = :id
                """);
        // Los desembolsos ya hechos referencian el metodo de cobro: queda sin datos de la cuenta.
        run(userId, """
                UPDATE metodos_cobro_usuario
                SET alias_metodo = 'Eliminado', referencia_tokenizada = 'eliminado-' || id_metodo_cobro,
                    ultimos_cuatro = NULL, predeterminado = false, estado_metodo = 'ELIMINADO'
                WHERE id_usuario = :id
                """);
        jdbc.update("""
                UPDATE publicaciones SET estado_publicacion = 'ELIMINADA', contenido = :texto
                WHERE id_usuario = :id
                """, Map.of("id", userId, "texto", DELETED_TEXT));
        jdbc.update("""
                UPDATE comentarios_publicacion SET estado_comentario = 'ELIMINADO', contenido = :texto
                WHERE id_usuario = :id
                """, Map.of("id", userId, "texto", DELETED_TEXT));
        run(userId, """
                UPDATE usuarios_estudiantes
                SET carnet_universitario = NULL, id_carrera = NULL, estado_perfil_estudiante = 'ELIMINADO'
                WHERE id_usuario = :id
                """);
        // El dominio .invalid no existe ni puede existir, y la clave no es un hash: nadie entra.
        // El identificador publico cambia porque Didit guarda el anterior junto al documento.
        run(userId, """
                UPDATE usuarios
                SET nombre = 'Cuenta', apellido = 'eliminada', nombre_usuario = 'eliminado' || id_usuario,
                    correo = 'eliminado' || id_usuario || '@cuenta.invalid', password_hash = '!',
                    telefono = NULL, direccion = NULL, id_universidad = NULL, fcm_token = NULL,
                    uuid_publico = gen_random_uuid(), estado_usuario = 'ELIMINADO'
                WHERE id_usuario = :id
                """);
    }

    private void run(Integer userId, String sql) {
        jdbc.update(sql, Map.of("id", userId));
    }

    private InvalidCredentialsException sessionEnded() {
        return new InvalidCredentialsException("Tu sesión ya no es válida.");
    }
}
