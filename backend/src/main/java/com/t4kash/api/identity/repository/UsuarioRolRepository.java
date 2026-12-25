package com.t4kash.api.identity.repository;

import com.t4kash.api.marketplace.entity.Usuario;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface UsuarioRolRepository extends Repository<Usuario, Integer> {
    @Query(
            value = """
                    SELECT r.nombre_rol
                    FROM roles r
                    INNER JOIN usuario_roles ur ON ur.id_rol = r.id_rol
                    WHERE ur.id_usuario = :idUsuario
                    ORDER BY r.nombre_rol
                    """,
            nativeQuery = true
    )
    List<String> findRoleNames(@Param("idUsuario") Integer idUsuario);

    @Query(
            value = """
                    SELECT u.id_usuario
                    FROM usuarios u
                    INNER JOIN usuario_roles ur ON ur.id_usuario = u.id_usuario
                    INNER JOIN roles r ON r.id_rol = ur.id_rol
                    WHERE r.nombre_rol = :nombreRol
                      AND u.estado_usuario = 'ACTIVO'
                    ORDER BY u.id_usuario
                    """,
            nativeQuery = true
    )
    List<Integer> findActiveUserIds(@Param("nombreRol") String nombreRol);

    @Modifying
    @Query(
            value = """
                    INSERT INTO usuario_roles (id_usuario, id_rol)
                    SELECT :idUsuario, id_rol
                    FROM roles
                    WHERE nombre_rol = :nombreRol
                    ON CONFLICT (id_usuario, id_rol) DO NOTHING
                    """,
            nativeQuery = true
    )
    int assignRole(
            @Param("idUsuario") Integer idUsuario,
            @Param("nombreRol") String nombreRol
    );

    @Modifying
    @Query(
            value = """
                    DELETE FROM usuario_roles
                    WHERE id_usuario = :idUsuario
                      AND id_rol IN (SELECT id_rol FROM roles WHERE nombre_rol = :nombreRol)
                    """,
            nativeQuery = true
    )
    int removeRole(
            @Param("idUsuario") Integer idUsuario,
            @Param("nombreRol") String nombreRol
    );
}
