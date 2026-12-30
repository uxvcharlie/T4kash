package com.t4kash.app.ui.screen

import com.google.gson.Gson
import com.t4kash.app.ui.model.DeliveryDto
import com.t4kash.app.ui.model.JobDto
import com.t4kash.app.ui.model.PaymentDto

internal const val CLIENT_ID = 1
internal const val STUDENT_ID = 2
internal const val NOW = "2026-12-24T10:00:00"

/** 500 acordados: el cliente paga 550 y el estudiante recibe 475. */
internal fun protectedPayment(
    status: String,
    canPay: Boolean = false,
    expiresAt: String? = null,
    id: Int = 3
): PaymentDto = PaymentDto(
    idPago = id,
    idTrabajo = 9,
    idCliente = CLIENT_ID,
    idEstudiante = STUDENT_ID,
    proveedorPago = "PAGADITO",
    entornoPago = "SANDBOX",
    metodoPago = "PAGADITO",
    monedaCobro = "NIO",
    montoEstudiante = 475.0,
    porcentajeComisionPlataforma = 15.0,
    comisionPlataforma = 75.0,
    comisionCliente = 50.0,
    comisionEstudiante = 25.0,
    comisionProcesador = 0.0,
    impuestoProcesador = 0.0,
    montoTotalCliente = 550.0,
    estadoPago = status,
    referenciaComercio = null,
    fechaCreacion = NOW,
    fechaActualizacion = NOW,
    fechaExpiracion = expiresAt,
    fechaConfirmacion = null,
    fechaLiberacion = null,
    puedePagar = canPay
)

internal fun cashPayment(status: String = "PAGO_EXTERNO_PENDIENTE"): PaymentDto =
    protectedPayment(status).copy(
        entornoPago = "EXTERNO",
        metodoPago = "EFECTIVO",
        montoEstudiante = 500.0,
        comisionPlataforma = 0.0,
        comisionCliente = 0.0,
        comisionEstudiante = 0.0,
        montoTotalCliente = 500.0
    )

internal fun job(
    status: String,
    payment: PaymentDto? = protectedPayment("FONDOS_RETENIDOS"),
    deadline: String? = "2026-12-30T10:00:00",
    id: Int = 9
): JobDto = Gson().fromJson(
    """{"idTrabajo":$id,"idTarea":7,"idEstudiante":$STUDENT_ID,"idCliente":$CLIENT_ID,
        "fechaInicio":"2026-12-20T10:00:00","estadoTrabajo":"$status"}""",
    JobDto::class.java
).copy(pago = payment, fechaEntregaEsperada = deadline)

internal fun delivery(status: String): DeliveryDto = Gson().fromJson(
    """{"idEntrega":5,"idTrabajo":9,"descripcionEntrega":"","fechaEntrega":"","estadoEntrega":"$status","comentarios":[],"revisiones":[]}""",
    DeliveryDto::class.java
)
