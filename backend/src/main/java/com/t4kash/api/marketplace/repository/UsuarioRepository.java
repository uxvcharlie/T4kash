package com.t4kash.api.marketplace.repository;

import com.t4kash.api.marketplace.entity.Usuario;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

public interface UsuarioRepository extends JpaRepository<Usuario, Integer> {
    Optional<Usuario> findByCorreoIgnoreCase(String correo);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT usuario FROM Usuario usuario WHERE usuario.idUsuario = :id")
    Optional<Usuario> findByIdForUpdate(@Param("id") Integer id);

    /**
     * Bloquea la cuenta y dice en que estado quedo. No frena a quien solo la referencia (avisos,
     * auditoria), asi dos administradores no se traban entre si, pero si a quien la elimina.
     */
    @Query(value = "SELECT estado_usuario FROM usuarios WHERE id_usuario = :id FOR NO KEY UPDATE", nativeQuery = true)
    Optional<String> lockAndGetState(@Param("id") Integer id);

    boolean existsByCorreoIgnoreCase(String correo);

    boolean existsByNombreUsuarioIgnoreCase(String nombreUsuario);

    boolean existsByNombreUsuarioIgnoreCaseAndIdUsuarioNot(
            String nombreUsuario,
            Integer idUsuario
    );

    Optional<Usuario> findByNombreUsuarioIgnoreCaseAndEstadoUsuarioIgnoreCase(
            String nombreUsuario,
            String estadoUsuario
    );

    /**
     * Un token FCM identifica un dispositivo: si otra cuenta lo tenia (el
     * telefono cambio de sesion), deja de recibir sus notificaciones.
     */
    @Modifying
    @Query("""
            UPDATE Usuario usuario
            SET usuario.fcmToken = NULL
            WHERE usuario.fcmToken = :token
              AND usuario.idUsuario <> :idUsuario
            """)
    int releaseFcmTokenFromOtherUsers(
            @Param("token") String token,
            @Param("idUsuario") Integer idUsuario
    );

    /**
     * Hace esperar a quien registre el mismo telefono a la vez. Sin esto, dos cuentas no se ven
     * entre si hasta confirmar y la segunda choca con el indice unico.
     */
    @Query(value = "SELECT 1 FROM (SELECT pg_advisory_xact_lock(hashtext(:token))) espera", nativeQuery = true)
    Integer lockFcmToken(@Param("token") String token);

    /** Olvida un token que Firebase rechazo, salvo que la cuenta ya haya registrado otro. */
    @Transactional
    @Modifying
    @Query("""
            UPDATE Usuario usuario
            SET usuario.fcmToken = NULL
            WHERE usuario.idUsuario = :idUsuario
              AND usuario.fcmToken = :token
            """)
    int clearFcmToken(@Param("idUsuario") Integer idUsuario, @Param("token") String token);
}
