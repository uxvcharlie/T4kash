package com.t4kash.api.finance.repository;

import com.t4kash.api.finance.entity.EstadoRetiro;
import com.t4kash.api.finance.entity.Retiro;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface RetiroRepository extends JpaRepository<Retiro, Integer> {
    List<Retiro> findByIdUsuarioOrderByFechaSolicitudDescIdRetiroDesc(Integer idUsuario, Pageable pageable);

    /** Los mas viejos primero: son los que llevan mas tiempo esperando. */
    List<Retiro> findByEstadoRetiroOrderByFechaSolicitudAscIdRetiroAsc(EstadoRetiro estado, Pageable pageable);

    boolean existsByIdUsuarioAndEstadoRetiroIn(Integer idUsuario, Collection<EstadoRetiro> estados);

    boolean existsByIdMetodoCobro(Integer idMetodoCobro);

    /** De quien es, sin cargar la entidad: hay que bloquear a la persona antes de leer el retiro. */
    @Query("SELECT retiro.idUsuario FROM Retiro retiro WHERE retiro.idRetiro = :id")
    Optional<Integer> findOwnerId(@Param("id") Integer id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT retiro FROM Retiro retiro WHERE retiro.idRetiro = :id AND retiro.idUsuario = :idUsuario")
    Optional<Retiro> findOwnedForUpdate(@Param("id") Integer id, @Param("idUsuario") Integer idUsuario);

    /** En una sola consulta: con varias, un retiro que cambia de estado se contaria dos veces o ninguna. */
    @Query("""
            SELECT retiro.estadoRetiro AS estado, SUM(retiro.monto) AS total FROM Retiro retiro
            WHERE retiro.idUsuario = :idUsuario AND retiro.entornoPago = :entorno
            GROUP BY retiro.estadoRetiro
            """)
    List<WithdrawalTotalProjection> sumByState(
            @Param("idUsuario") Integer idUsuario,
            @Param("entorno") String entorno
    );
}
