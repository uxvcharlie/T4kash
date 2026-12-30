package com.t4kash.api.finance.repository;

import com.t4kash.api.finance.entity.MetodoCobro;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

public interface MetodoCobroRepository extends JpaRepository<MetodoCobro, Integer> {
    /** La cuenta vigente: el indice uq_metodos_cobro_usuario_predeterminado no deja tener dos. */
    @Query("""
            SELECT metodo FROM MetodoCobro metodo
            WHERE metodo.idUsuario = :idUsuario
              AND metodo.moneda = 'NIO'
              AND metodo.predeterminado = true
              AND metodo.estadoMetodo = 'ACTIVO'
            """)
    Optional<MetodoCobro> findActive(@Param("idUsuario") Integer idUsuario);

    @Query("""
            SELECT metodo FROM MetodoCobro metodo
            WHERE metodo.numeroCuenta IS NOT NULL
              AND metodo.numeroCuenta NOT LIKE CONCAT(:prefijo, '%')
            ORDER BY metodo.idMetodoCobro
            """)
    List<MetodoCobro> findNotEncryptedWith(@Param("prefijo") String prefijo);

    @Transactional
    @Modifying
    @Query("""
            UPDATE MetodoCobro metodo SET metodo.numeroCuenta = :nuevo
            WHERE metodo.idMetodoCobro = :id AND metodo.numeroCuenta = :anterior
            """)
    int replaceNumber(
            @Param("id") Integer id,
            @Param("anterior") String anterior,
            @Param("nuevo") String nuevo
    );
}
