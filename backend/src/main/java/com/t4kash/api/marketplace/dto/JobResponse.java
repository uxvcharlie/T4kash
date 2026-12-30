package com.t4kash.api.marketplace.dto;

import com.t4kash.api.identity.dto.PublicIdentityResponse;
import com.t4kash.api.finance.dto.PaymentResponse;
import com.t4kash.api.marketplace.entity.Tarea;
import com.t4kash.api.marketplace.entity.TrabajoAsignado;

import java.time.LocalDateTime;

public record JobResponse(
        Integer idTrabajo,
        Integer idTarea,
        Integer idEstudiante,
        LocalDateTime fechaInicio,
        LocalDateTime fechaEntregaEsperada,
        String estadoTrabajo,
        PublicIdentityResponse estudiante,
        PaymentResponse pago,
        Integer idCliente,
        String tituloTarea,
        PublicIdentityResponse cliente,
        LocalDateTime fechaLimitePago
) {
    public static JobResponse fromEntity(TrabajoAsignado trabajo, Tarea tarea) {
        return new JobResponse(
                trabajo.getIdTrabajo(),
                trabajo.getIdTarea(),
                trabajo.getIdEstudiante(),
                trabajo.getFechaInicio(),
                trabajo.getFechaEntregaEsperada(),
                trabajo.getEstadoTrabajo(),
                null,
                null,
                tarea.getIdCliente(),
                tarea.getTitulo(),
                null,
                null
        );
    }

    public JobResponse withParticipants(
            PublicIdentityResponse publicStudent,
            PublicIdentityResponse publicClient
    ) {
        return new JobResponse(
                idTrabajo, idTarea, idEstudiante, fechaInicio,
                fechaEntregaEsperada, estadoTrabajo, publicStudent, pago,
                idCliente, tituloTarea, publicClient, fechaLimitePago
        );
    }

    public JobResponse withPayment(PaymentResponse payment) {
        return new JobResponse(
                idTrabajo, idTarea, idEstudiante, fechaInicio,
                fechaEntregaEsperada, estadoTrabajo, estudiante, payment,
                idCliente, tituloTarea, cliente, fechaLimitePago
        );
    }

    public JobResponse withPaymentDeadline(LocalDateTime deadline) {
        return new JobResponse(
                idTrabajo, idTarea, idEstudiante, fechaInicio,
                fechaEntregaEsperada, estadoTrabajo, estudiante, pago,
                idCliente, tituloTarea, cliente, deadline
        );
    }
}
