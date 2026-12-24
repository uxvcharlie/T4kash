package com.t4kash.app.ui.model

data class ReportUserRequest(
    val categoria: String,
    val descripcion: String?
)

data class DeleteAccountRequest(
    val password: String
)

data class AdminRefundDto(
    val idReembolso: Int,
    val idPago: Int,
    val idTrabajo: Int?,
    val cliente: String?,
    val monto: Double,
    val moneda: String?,
    val motivo: String?,
    val estado: String,
    val referenciaProveedor: String?,
    val fechaSolicitud: String?
)

data class ConfirmRefundRequest(
    val referencia: String
)
