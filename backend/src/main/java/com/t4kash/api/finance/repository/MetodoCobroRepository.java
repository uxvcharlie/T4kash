package com.t4kash.api.finance.repository;

import com.t4kash.api.finance.entity.MetodoCobro;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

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
}
