package com.t4kash.app.ui.screen

import com.t4kash.app.ui.components.humanizeCode
import com.t4kash.app.ui.model.SavePayoutAccountRequest
import java.util.Locale

/** Los bancos que acepta el servidor (`banco`). */
internal val PAYOUT_BANKS = listOf(
    "BAC" to "BAC",
    "BANPRO" to "Banpro",
    "LAFISE" to "LAFISE",
    "FICOHSA" to "Ficohsa",
    "BDF" to "BDF",
    "AVANZ" to "Avanz",
    "ATLANTIDA" to "Atlántida"
)

internal val PAYOUT_ACCOUNT_TYPES = listOf("AHORRO", "CORRIENTE")

internal fun accountTypeLabel(code: String?): String =
    when (code.orEmpty().trim().uppercase(Locale.ROOT)) {
        "AHORRO" -> "Ahorro"
        "CORRIENTE" -> "Corriente"
        else -> humanizeCode(code, emptyValue = "Sin definir")
    }

/** El nombre que manda el servidor o, si falta, el que conoce la app. */
internal fun bankName(name: String?, code: String?): String =
    name?.takeIf { it.isNotBlank() }
        ?: PAYOUT_BANKS.firstOrNull { it.first.equals(code?.trim(), ignoreCase = true) }?.second
        ?: humanizeCode(code, emptyValue = "Banco sin definir")

/** Los campos con error posible, en el orden en que aparecen en la pantalla. */
internal enum class PayoutAccountField { BANK, TYPE, HOLDER, NUMBER, REPEATED_NUMBER, PASSWORD }

/** No es una `data class`: su `toString()` pondría el número y la contraseña en un registro. */
internal class PayoutAccountForm(
    val bank: String?,
    val type: String?,
    val holder: String,
    val number: String,
    val repeatedNumber: String,
    val password: String
) {
    /** El mensaje de cada campo que impide guardar. Vacío si está listo. */
    fun errors(): Map<PayoutAccountField, String> = buildMap {
        if (bank == null) put(PayoutAccountField.BANK, "Elegí tu banco.")
        if (type == null) put(PayoutAccountField.TYPE, "Elegí el tipo de cuenta.")
        if (holder.trim().length < MIN_HOLDER_LENGTH) {
            put(PayoutAccountField.HOLDER, "Escribí el nombre como aparece en el banco.")
        }
        numberError()?.let { put(PayoutAccountField.NUMBER, it) }
        if (repeatedNumber.isBlank()) {
            put(PayoutAccountField.REPEATED_NUMBER, "Escribí el número otra vez.")
        } else if (accountDigits(repeatedNumber) != accountDigits(number)) {
            put(PayoutAccountField.REPEATED_NUMBER, "Los dos números no coinciden.")
        }
        if (password.isEmpty()) put(PayoutAccountField.PASSWORD, "Escribí tu contraseña.")
    }

    /** El pedido para el servidor, o `null` si todavía hay errores. */
    fun toRequest(): SavePayoutAccountRequest? {
        if (errors().isNotEmpty()) return null
        return SavePayoutAccountRequest(
            banco = bank ?: return null,
            tipoCuenta = type ?: return null,
            titular = holder.trim(),
            numeroCuenta = accountDigits(number) ?: return null,
            password = password
        )
    }

    private fun numberError(): String? {
        val digits = accountDigits(number)
        return when {
            number.isBlank() -> "Escribí el número de tu cuenta."
            digits == null -> "Usá solo números. También valen los espacios y los guiones."
            digits.length !in MIN_ACCOUNT_DIGITS..MAX_ACCOUNT_DIGITS ->
                "Tiene que tener entre $MIN_ACCOUNT_DIGITS y $MAX_ACCOUNT_DIGITS dígitos. " +
                    "Escribiste ${digits.length}."

            else -> null
        }
    }
}

/** Solo los dígitos, o `null` si hay algo más que espacios y guiones. */
internal fun accountDigits(text: String): String? {
    val clean = text.filterNot { it.isWhitespace() || it == '-' }
    return clean.takeIf { digits -> digits.all { it in '0'..'9' } }
}

/** En grupos de cuatro, para compararlo de un vistazo con el del banco. */
internal fun groupedAccountNumber(number: String): String = number.chunked(4).joinToString(" ")

internal const val MAX_HOLDER_LENGTH = 120
private const val MIN_HOLDER_LENGTH = 3
private const val MIN_ACCOUNT_DIGITS = 6
private const val MAX_ACCOUNT_DIGITS = 20
