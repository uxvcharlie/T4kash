package com.t4kash.app.ui.model

/** Dónde recibe la persona. El servidor nunca devuelve el número completo. */
data class PayoutAccountDto(
    val banco: String?,
    val nombreBanco: String?,
    val tipoCuenta: String?,
    val titular: String?,
    val ultimosCuatro: String?,
    val fechaActualizacion: String?
)

/** No es una `data class`: su `toString()` pondría el número y la contraseña en un registro. */
class SavePayoutAccountRequest(
    val banco: String,
    val tipoCuenta: String,
    val titular: String,
    val numeroCuenta: String,
    val password: String
)

data class RequestWithdrawalRequest(
    val monto: Double
)

data class WithdrawalDto(
    val idRetiro: Int,
    val monto: Double,
    val moneda: String?,
    val estado: String?,
    val esPrueba: Boolean?,
    val nombreBanco: String?,
    val ultimosCuatro: String?,
    val referencia: String?,
    val motivoRechazo: String?,
    val fechaSolicitud: String?,
    val fechaActualizacion: String?,
    val fechaPago: String?
)

/** [numeroCuenta] solo viene mientras el retiro está en proceso. */
data class AdminWithdrawalDto(
    val idRetiro: Int,
    val monto: Double,
    val estado: String?,
    val esPrueba: Boolean?,
    val nombreBanco: String?,
    val ultimosCuatro: String?,
    val fechaSolicitud: String?,
    val persona: PublicIdentityDto?,
    val titular: String?,
    val tipoCuenta: String?,
    val atendidoPor: PublicIdentityDto?,
    val numeroCuenta: String?
) {
    // El número completo no puede terminar en un registro.
    override fun toString(): String = "AdminWithdrawalDto(idRetiro=$idRetiro, estado=$estado)"
}

data class PayWithdrawalRequest(
    val referencia: String
)

data class RejectWithdrawalRequest(
    val motivo: String
)
