package com.t4kash.api.moderation.repository;

import com.t4kash.api.moderation.entity.BloqueoUsuario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface BloqueoUsuarioRepository extends JpaRepository<BloqueoUsuario, Integer> {
    List<BloqueoUsuario> findByIdUsuarioBloqueaOrderByFechaBloqueoDescIdBloqueoDesc(Integer idUsuarioBloquea);

    /** Bloquear dos veces, incluso a la vez, deja un solo bloqueo. */
    @Modifying
    @Query(value = """
            INSERT INTO bloqueos_usuarios (id_usuario_bloquea, id_usuario_bloqueado, motivo, fecha_bloqueo)
            VALUES (:bloquea, :bloqueado, :motivo, :fecha)
            ON CONFLICT (id_usuario_bloquea, id_usuario_bloqueado) DO NOTHING
            """, nativeQuery = true)
    void block(
            @Param("bloquea") Integer bloquea,
            @Param("bloqueado") Integer bloqueado,
            @Param("motivo") String motivo,
            @Param("fecha") LocalDateTime fecha
    );

    @Modifying
    @Query("""
            DELETE FROM BloqueoUsuario bloqueo
            WHERE bloqueo.idUsuarioBloquea = :bloquea
              AND bloqueo.idUsuarioBloqueado = :bloqueado
            """)
    void unblock(@Param("bloquea") Integer bloquea, @Param("bloqueado") Integer bloqueado);

    /** En cualquiera de los dos sentidos. */
    @Query("""
            SELECT COUNT(bloqueo) > 0 FROM BloqueoUsuario bloqueo
            WHERE (bloqueo.idUsuarioBloquea = :una AND bloqueo.idUsuarioBloqueado = :otra)
               OR (bloqueo.idUsuarioBloquea = :otra AND bloqueo.idUsuarioBloqueado = :una)
            """)
    boolean existsBetween(@Param("una") Integer una, @Param("otra") Integer otra);
}
