package com.t4kash.api.config;

import org.flywaydb.core.Flyway;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.flyway.FlywayMigrationStrategy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Activa RLS en el historial de Flyway, la unica tabla que la clave publica de Supabase podia leer.
 *
 * <p>No puede ir en una migracion: mientras corren, Flyway tiene la tabla tomada desde otra conexion
 * y el ALTER TABLE se queda esperando para siempre. Flyway la sigue usando igual porque es su duenio.
 */
@Configuration
public class FlywayConfig {
    private static final Logger LOGGER = LoggerFactory.getLogger(FlywayConfig.class);

    @Bean
    FlywayMigrationStrategy migrateAndProtectHistory() {
        return flyway -> {
            flyway.migrate();
            protectHistory(flyway);
        };
    }

    private void protectHistory(Flyway flyway) {
        String table = flyway.getConfiguration().getTable();
        JdbcTemplate jdbcTemplate = new JdbcTemplate(flyway.getConfiguration().getDataSource());
        try {
            // Solo la primera vez: el ALTER TABLE pide la tabla en exclusiva.
            Boolean exposed = jdbcTemplate.queryForObject(
                    """
                    SELECT EXISTS (
                        SELECT 1 FROM pg_class
                        WHERE relname = ? AND relnamespace = current_schema()::regnamespace
                          AND NOT relrowsecurity
                    )
                    """,
                    Boolean.class,
                    table
            );
            if (Boolean.TRUE.equals(exposed)) {
                jdbcTemplate.execute("""
                        DO $$ BEGIN
                            SET LOCAL lock_timeout = '10s';
                            ALTER TABLE "%s" ENABLE ROW LEVEL SECURITY;
                        END $$
                        """.formatted(table));
            }
        } catch (DataAccessException exception) {
            // No vale la pena dejar el API fuera de linea por esto: se reintenta en cada arranque.
            LOGGER.error("No se pudo activar RLS en {}: {}", table, exception.getMessage());
        }
    }
}
