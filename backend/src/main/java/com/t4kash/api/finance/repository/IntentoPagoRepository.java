package com.t4kash.api.finance.repository;

import com.t4kash.api.finance.entity.IntentoPago;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface IntentoPagoRepository extends JpaRepository<IntentoPago, Long> {
    Optional<IntentoPago> findByReferenciaComercio(String referenciaComercio);
    Optional<IntentoPago> findByReferenciaProveedor(String referenciaProveedor);
    Optional<IntentoPago> findFirstByIdPagoOrderByIdIntentoDesc(Integer idPago);

    /** Solo el id: el intento se lee despues de bloquear el pago, para no trabajar con datos viejos. */
    @Query("SELECT intento.idPago FROM IntentoPago intento WHERE intento.referenciaComercio = :referenciaComercio")
    Optional<Integer> findPaymentIdByReferenciaComercio(
            @Param("referenciaComercio") String referenciaComercio
    );
}
