package com.t4kash.api.maintenance;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Borra los registros de acceso que ya no sirven: intentos de inicio de sesion, sesiones, codigos
 * y tokens de recuperacion vencidos. Guardan correos e IP, y crecian sin limite.
 *
 * <p>Cada lote se confirma por separado para no retener bloqueos sobre tablas que usa el inicio de
 * sesion; lo que quede despues del ultimo lote se borra en la siguiente corrida.
 */
@Component
class ExpiredAccessCleaner {
    private static final int MAX_BATCHES = 100;
    /**
     * De verificaciones_usuario solo salen los codigos que se enviaron por correo. La constancia
     * de un correo ya verificado y las solicitudes de perfil estudiantil, con sus documentos, no.
     */
    private static final List<Target> TARGETS = List.of(
            new Target("intentos_login", "id_intento", "fecha_intento < ?"),
            new Target("sesiones_usuario", "id_sesion", "fecha_expiracion < ?"),
            new Target("tokens_recuperacion_password", "id_token", "fecha_expiracion < ?"),
            new Target("verificaciones_usuario", "id_verificacion", """
                    fecha_expiracion < ?
                    AND (tipo_verificacion = 'INICIO_SESION_2FA'
                         OR (tipo_verificacion = 'CORREO_INSTITUCIONAL'
                             AND estado_verificacion <> 'VERIFICADO'))
                    """)
    );

    private final JdbcTemplate jdbcTemplate;
    private final int retentionDays;
    private final int batchSize;

    ExpiredAccessCleaner(
            JdbcTemplate jdbcTemplate,
            @Value("${app.maintenance.access-retention-days:30}") int retentionDays,
            @Value("${app.maintenance.batch-size:1000}") int batchSize,
            @Value("${app.auth.login-window-minutes:15}") int loginWindowMinutes,
            @Value("${app.auth.login-lock-minutes:15}") int loginLockMinutes
    ) {
        this.jdbcTemplate = jdbcTemplate;
        // Borrar intentos que el bloqueo todavia cuenta lo levantaria antes de tiempo.
        int longestLockDays = Math.max(loginWindowMinutes, loginLockMinutes) / (24 * 60) + 1;
        this.retentionDays = Math.max(retentionDays, longestLockDays);
        this.batchSize = Math.max(1, batchSize);
    }

    int clean() {
        LocalDateTime cutoff = LocalDateTime.now().minusDays(retentionDays);
        return TARGETS.stream().mapToInt(target -> clean(target, cutoff)).sum();
    }

    private int clean(Target target, LocalDateTime cutoff) {
        String sql = "DELETE FROM %1$s WHERE %2$s IN (SELECT %2$s FROM %1$s WHERE %3$s LIMIT ?)"
                .formatted(target.table(), target.key(), target.condition());
        int total = 0;
        for (int batch = 0; batch < MAX_BATCHES; batch++) {
            int deleted = jdbcTemplate.update(sql, cutoff, batchSize);
            total += deleted;
            if (deleted < batchSize) {
                break;
            }
        }
        return total;
    }

    private record Target(String table, String key, String condition) {
    }
}
