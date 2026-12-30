package com.t4kash.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Reproduce el primer arranque con Flyway contra una base como la de
 * produccion: ya tiene el esquema previo (V1) y no tiene historial de Flyway.
 * Flyway debe marcar la linea base sin ejecutarla, aplicar las migraciones que siguen y dejar que
 * Hibernate valide las entidades.
 */
@SpringBootTest
@Testcontainers(disabledWithoutDocker = true)
class FlywayBaselineIntegrationTest {
    @Container
    static final PostgreSQLContainer<?> POSTGRESQL =
            new PostgreSQLContainer<>("postgres:17-alpine")
                    .withDatabaseName("t4kash")
                    .withUsername("t4kash")
                    .withPassword("t4kash")
                    .withInitScripts(
                            "db/migration/V1__linea_base.sql",
                            "db/datos_previos_a_flyway.sql"
                    );

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRESQL::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRESQL::getUsername);
        registry.add("spring.datasource.password", POSTGRESQL::getPassword);
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
    }

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void baselinesTheExistingSchemaAndAppliesOnlyTheNewMigrations() {
        List<Map<String, Object>> history = jdbcTemplate.queryForList(
                "SELECT version, type, success FROM flyway_schema_history ORDER BY installed_rank"
        );

        assertThat(history).extracting(row -> row.get("version")).containsExactly("1", "2", "3", "4", "5", "6", "7", "8", "9");
        assertThat(history.get(0).get("type")).isEqualTo("BASELINE");
        assertThat(history.subList(1, history.size()))
                .allMatch(row -> "SQL".equals(row.get("type")));
        assertThat(history).allMatch(row -> Boolean.TRUE.equals(row.get("success")));

        Integer splitColumns = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*) FROM information_schema.columns
                WHERE table_name = 'pagos'
                  AND column_name IN ('comision_cliente', 'comision_estudiante')
                """,
                Integer.class
        );
        assertThat(splitColumns).isEqualTo(2);
    }

    @Test
    void keepsPreviousCheckoutsTraceableAndFixesThePriceOfPendingApplications() {
        assertThat(jdbcTemplate.queryForList(
                "SELECT id_pago, referencia_comercio, referencia_proveedor FROM intentos_pago"
        )).singleElement().satisfies(attempt -> assertThat(attempt)
                .containsEntry("id_pago", 831)
                .containsEntry("referencia_comercio", "T4KASH-PREVIO-1")
                .containsEntry("referencia_proveedor", "token-previo"));

        assertThat(jdbcTemplate.queryForObject(
                "SELECT precio_propuesto FROM postulaciones WHERE id_postulacion = 842",
                BigDecimal.class
        )).isEqualByComparingTo("250");
        assertThat(jdbcTemplate.queryForObject(
                "SELECT precio_propuesto FROM postulaciones WHERE id_postulacion = 841",
                BigDecimal.class
        )).isNull();
    }

    @Test
    void movesServerDatesFromUtcToNicaraguaTimeAndKeepsTheDeadlinesPeopleChose() {
        assertThat(dates("SELECT fecha_inicio, fecha_expiracion FROM sesiones_usuario"))
                .containsExactly("2026-12-01T12:00", "2026-12-31T12:00");
        assertThat(dates("""
                SELECT fecha_publicacion, fecha_limite_postulacion, fecha_limite FROM tareas WHERE id_tarea = 811
                """)).containsExactly("2026-12-01T12:00", "2026-12-10T20:00", "2026-12-12T20:00");
        assertThat(dates("""
                SELECT fecha_inicio, fecha_entrega_esperada FROM trabajos_asignados WHERE id_trabajo = 821
                """)).containsExactly("2026-12-01T20:00", "2026-12-12T20:00");
        assertThat(dates("""
                SELECT fecha_publicacion, fecha_limite_postulacion, fecha_limite FROM tareas WHERE id_tarea = 814
                """)).containsExactly("2026-12-01T12:00", "2026-12-02T12:00", "2026-12-02T15:00");
        assertThat(dates("""
                SELECT fecha_inicio, fecha_entrega_esperada FROM trabajos_asignados WHERE id_trabajo = 824
                """)).containsExactly("2026-12-01T13:00", "2026-12-01T16:00");
    }

    @Test
    void fixesTheCatalogSpellingWithoutTouchingWhatSomeoneAlreadyEdited() {
        assertThat(jdbcTemplate.queryForList(
                "SELECT nombre_categoria FROM categorias_tarea WHERE id_categoria IN (1, 3) ORDER BY id_categoria",
                String.class
        )).containsExactly("Clases particulares", "Diseño");
    }

    @Test
    void aRepeatedPushTokenStaysOnlyWithTheAccountThatUsedItLast() {
        assertThat(jdbcTemplate.queryForList(
                "SELECT id_usuario FROM usuarios WHERE fcm_token = 'token-repetido'", Integer.class
        )).containsExactly(801);
    }

    @Test
    void aPayoutMethodWithoutABankAccountStopsBeingTheActiveOne() {
        assertThat(jdbcTemplate.queryForMap(
                "SELECT estado_metodo, predeterminado, numero_cuenta FROM metodos_cobro_usuario WHERE id_usuario = 802"
        )).containsEntry("estado_metodo", "INACTIVO").containsEntry("predeterminado", false)
                .containsEntry("numero_cuenta", null);
    }

    private List<String> dates(String query) {
        return jdbcTemplate.queryForMap(query).values().stream()
                .map(value -> ((Timestamp) value).toLocalDateTime().toString())
                .toList();
    }
}
