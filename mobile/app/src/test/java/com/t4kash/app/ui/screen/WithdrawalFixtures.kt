package com.t4kash.app.ui.screen

import com.google.gson.Gson
import com.t4kash.app.ui.model.AdminWithdrawalDto
import com.t4kash.app.ui.model.PayoutAccountDto
import com.t4kash.app.ui.model.SavePayoutAccountRequest
import com.t4kash.app.ui.model.WalletDto
import com.t4kash.app.ui.model.WithdrawalDto

internal const val ACCOUNT_NUMBER = "0011223344"

internal fun withdrawal(id: Int, status: String?, amount: Double = 250.0): WithdrawalDto =
    WithdrawalDto(
        idRetiro = id,
        monto = amount,
        moneda = "NIO",
        estado = status,
        esPrueba = false,
        nombreBanco = "BAC",
        ultimosCuatro = "3344",
        referencia = null,
        motivoRechazo = null,
        fechaSolicitud = NOW,
        fechaActualizacion = NOW,
        fechaPago = null
    )

internal val payoutAccount = PayoutAccountDto(
    banco = "BAC",
    nombreBanco = "BAC",
    tipoCuenta = "AHORRO",
    titular = "Luis Mora",
    ultimosCuatro = "3344",
    fechaActualizacion = NOW
)

internal fun accountRequest() = SavePayoutAccountRequest(
    banco = "BAC",
    tipoCuenta = "AHORRO",
    titular = "Luis Mora",
    numeroCuenta = ACCOUNT_NUMBER,
    password = "clave12345"
)

/** Lo que manda el servidor, con los campos nuevos que diga [extra]. */
internal fun wallet(available: Double, extra: String = ""","montoMinimoRetiro":100"""): WalletDto =
    Gson().fromJson(
        """{"moneda":"NIO","balanceDisponible":$available,"fondosRetenidos":0,"totalGanado":0,
            "pagos":[],"movimientos":[],"disputas":[],"reembolsos":[],"desembolsos":[]$extra}""",
        WalletDto::class.java
    )

internal fun adminWithdrawal(
    id: Int,
    status: String,
    takenBy: Int? = null,
    person: Int = STUDENT_ID,
    isTest: Boolean? = false
): AdminWithdrawalDto {
    fun identity(userId: Int, name: String) = """{"idUsuario":$userId,
        "nombreUsuario":"u$userId","nombreCompleto":"$name","estudianteVerificado":true}"""
    val number = if (status == "EN_PROCESO") "\"$ACCOUNT_NUMBER\"" else "null"
    return Gson().fromJson(
        """{"idRetiro":$id,"monto":250.0,"estado":"$status","esPrueba":$isTest,
            "nombreBanco":"BAC","ultimosCuatro":"3344","titular":"Luis Mora",
            "tipoCuenta":"AHORRO","persona":${identity(person, "Luis Mora")},
            "atendidoPor":${takenBy?.let { identity(it, "Admin $it") }},
            "numeroCuenta":$number}""",
        AdminWithdrawalDto::class.java
    )
}
