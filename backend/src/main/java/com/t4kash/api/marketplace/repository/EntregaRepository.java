package com.t4kash.api.marketplace.repository;

import com.t4kash.api.marketplace.entity.Entrega;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface EntregaRepository extends JpaRepository<Entrega, Integer> {
    List<Entrega> findByIdTrabajoOrderByFechaEntregaDesc(Integer idTrabajo);

    boolean existsByIdTrabajo(Integer idTrabajo);

    boolean existsByIdTrabajoAndEstadoEntrega(Integer idTrabajo, String estadoEntrega);

    /** Entregas de pagos protegidos que el cliente no respondio y a las que todavia no se les aviso. */
    @Query("""
            SELECT entrega.idEntrega FROM Entrega entrega, TrabajoAsignado trabajo, Pago pago
            WHERE trabajo.idTrabajo = entrega.idTrabajo AND pago.idTrabajo = trabajo.idTrabajo
              AND entrega.estadoEntrega = 'ENVIADA' AND trabajo.estadoTrabajo = 'EN_PROCESO'
              AND pago.estadoPago = 'FONDOS_RETENIDOS'
              AND entrega.fechaAvisoAprobacion IS NULL
              AND entrega.fechaEntrega <= :enviadaHasta
            ORDER BY entrega.fechaEntrega
            """)
    List<Integer> findUnansweredWithoutNotice(
            @Param("enviadaHasta") LocalDateTime enviadaHasta, Pageable pageable
    );

    @Query("""
            SELECT entrega.idEntrega FROM Entrega entrega, TrabajoAsignado trabajo, Pago pago
            WHERE trabajo.idTrabajo = entrega.idTrabajo AND pago.idTrabajo = trabajo.idTrabajo
              AND entrega.estadoEntrega = 'ENVIADA' AND trabajo.estadoTrabajo = 'EN_PROCESO'
              AND pago.estadoPago = 'FONDOS_RETENIDOS'
              AND entrega.fechaAvisoAprobacion <= :avisadaHasta
              AND entrega.fechaEntrega <= :enviadaHasta
            ORDER BY entrega.fechaEntrega
            """)
    List<Integer> findUnansweredNoticedBefore(
            @Param("avisadaHasta") LocalDateTime avisadaHasta,
            @Param("enviadaHasta") LocalDateTime enviadaHasta,
            Pageable pageable
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT entrega FROM Entrega entrega WHERE entrega.idEntrega = :idEntrega")
    Optional<Entrega> findByIdForUpdate(@Param("idEntrega") Integer idEntrega);
}
