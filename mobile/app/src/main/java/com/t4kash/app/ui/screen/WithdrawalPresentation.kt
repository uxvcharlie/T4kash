package com.t4kash.app.ui.screen

import com.t4kash.app.ui.components.T4StatusLabel
import com.t4kash.app.ui.components.T4StatusTone
import com.t4kash.app.ui.components.humanizeCode
import com.t4kash.app.ui.formatNioCurrency
import com.t4kash.app.ui.model.AdminWithdrawalDto
import com.t4kash.app.ui.model.PayoutAccountDto
import com.t4kash.app.ui.model.WalletDto
import com.t4kash.app.ui.model.WithdrawalDto
import com.t4kash.app.ui.viewmodel.WithdrawalsUiState
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale

/** Qué puede hacer la persona ahora con su saldo. */
internal sealed interface WithdrawalStep {
    /** El servidor es anterior a los retiros. */
    data object Unavailable : WithdrawalStep
    data object Loading : WithdrawalStep
    data class LoadFailed(val message: String) : WithdrawalStep

    /** Una solicitud salió y no se sabe si llegó: primero hay que consultar. */
    data object Uncertain : WithdrawalStep
    data class Open(val withdrawal: WithdrawalDto) : WithdrawalStep
    data object NoBalance : WithdrawalStep
    data object VerifyIdentity : WithdrawalStep
    data object AddAccount : WithdrawalStep

    /** Con [onlyFullBalance] el saldo no llega al mínimo y solo se puede retirar entero. */
    data class Ready(val onlyFullBalance: Boolean) : WithdrawalStep
}

/**
 * Decide la acción de la billetera. Sin saber si la identidad está verificada no se
 * bloquea a nadie: el servidor lo vuelve a revisar y lo explica.
 */
internal fun withdrawalStep(
    wallet: WalletDto,
    state: WithdrawalsUiState,
    identityVerified: Boolean?,
    isLoadingIdentity: Boolean
): WithdrawalStep {
    val withdrawals = state.withdrawals
    val open = openWithdrawal(withdrawals.orEmpty(), wallet.enRetiro)
    return when {
        !wallet.supportsWithdrawals || state.isUnsupported -> WithdrawalStep.Unavailable
        state.uncertainRequest != null -> WithdrawalStep.Uncertain
        withdrawals == null -> state.loadError?.let(WithdrawalStep::LoadFailed)
            ?: WithdrawalStep.Loading

        open != null -> WithdrawalStep.Open(open)
        cents(wallet.balanceDisponible).signum() <= 0 -> WithdrawalStep.NoBalance
        identityVerified == false -> WithdrawalStep.VerifyIdentity
        identityVerified == null && isLoadingIdentity -> WithdrawalStep.Loading
        state.account == null -> WithdrawalStep.AddAccount
        else -> WithdrawalStep.Ready(
            onlyFullBalance = cents(wallet.balanceDisponible) <= cents(wallet.minimumWithdrawal)
        )
    }
}

internal val WalletDto.supportsWithdrawals: Boolean
    get() = montoMinimoRetiro != null

internal val WalletDto.minimumWithdrawal: Double
    get() = montoMinimoRetiro ?: 0.0

/**
 * El retiro sin terminar. Solo puede haber uno. Uno con un estado que esta versión no
 * conoce cuenta como abierto si la billetera dice que hay dinero en retiro.
 */
internal fun openWithdrawal(
    withdrawals: List<WithdrawalDto>,
    inWithdrawal: Double?
): WithdrawalDto? =
    withdrawals.firstOrNull { it.estado.code() in OPEN_STATES }
        ?: withdrawals.firstOrNull()
            ?.takeIf { it.estado.code() !in CLOSED_STATES && (inWithdrawal ?: 0.0) > 0 }

/** Solo se puede cancelar antes de que alguien empiece la transferencia. */
internal val WithdrawalDto.canCancel: Boolean
    get() = estado.code() == "PENDIENTE"

/** El mensaje para el campo, o `null` si se puede pedir ese monto. */
internal fun withdrawalAmountError(text: String, available: Double, minimum: Double): String? {
    val amount = parseAmount(text)?.let(::cents)
    val balance = cents(available)
    return when {
        text.isBlank() -> "Escribí cuánto querés retirar."
        amount == null -> "No entendemos ese monto. Probá con 500 o 500.50."
        amount.signum() <= 0 -> "Tiene que ser mayor que cero."
        amount > balance -> "Es más de lo que tenés disponible: ${formatNioCurrency(available)}."
        amount < balance && balance <= cents(minimum) ->
            "Tu saldo no pasa del mínimo: solo lo podés retirar completo."

        amount < balance && amount < cents(minimum) ->
            "El mínimo es ${formatNioCurrency(minimum)}, salvo que retirés todo tu saldo."

        else -> null
    }
}

/** Estado de un retiro (`estado`). */
internal fun withdrawalStatusLabel(code: String?): T4StatusLabel = when (code.code()) {
    "PENDIENTE" -> T4StatusLabel("Pedido", T4StatusTone.PENDING)
    "EN_PROCESO" -> T4StatusLabel("En proceso", T4StatusTone.PROGRESS)
    "PAGADO" -> T4StatusLabel("Pagado", T4StatusTone.SUCCESS)
    "CANCELADO" -> T4StatusLabel("Cancelado", T4StatusTone.NEUTRAL)
    "RECHAZADO" -> T4StatusLabel("Rechazado", T4StatusTone.DANGER)
    else -> T4StatusLabel(humanizeCode(code, emptyValue = "Sin estado"), T4StatusTone.NEUTRAL)
}

/** Qué pasó con el dinero del retiro. */
internal fun withdrawalExplanation(withdrawal: WithdrawalDto): String? {
    val isTest = withdrawal.esPrueba == true
    return when (withdrawal.estado.code()) {
        "PENDIENTE" -> "Ese dinero está apartado de tu saldo. Todavía nadie empezó la " +
            "transferencia, así que lo podés cancelar."

        "EN_PROCESO" -> if (isTest) {
            "Administración lo está atendiendo. Es de prueba: no llega dinero real. Ya no se " +
                "puede cancelar."
        } else {
            "Administración está haciendo la transferencia a tu banco. Ya no se puede cancelar."
        }

        "PAGADO" -> if (isTest) {
            "Era un retiro de prueba: no llegó dinero real a tu banco."
        } else {
            "Te transferimos el dinero a tu cuenta."
        }

        "CANCELADO" -> "Lo cancelaste. El dinero volvió a tu saldo."
        "RECHAZADO" -> "No se hizo la transferencia. El dinero volvió a tu saldo."
        else -> null
    }
}

/** "BAC, terminada en 1234", con lo que haya mandado el servidor. */
internal fun accountSummary(bankName: String?, lastFour: String?): String = listOfNotNull(
    bankName?.takeIf { it.isNotBlank() },
    lastFour?.takeIf { it.isNotBlank() }?.let { "terminada en $it" }
).joinToString(", ").ifEmpty { "Cuenta sin datos" }

internal val PayoutAccountDto.summary: String
    get() = accountSummary(bankName(nombreBanco, banco), ultimosCuatro)

/** Cómo se atiende un retiro desde el panel de administración. */
internal enum class AdminWithdrawalAction {
    TAKE,
    PAY,

    /** Lo tomó otra persona: solo ella lo cierra, salvo que ya no sea administradora. */
    TAKEN_BY_OTHER,
    NONE
}

internal fun adminWithdrawalAction(
    withdrawal: AdminWithdrawalDto,
    adminId: Int?
): AdminWithdrawalAction = when {
    // El servidor también lo impide: nadie se paga a sí mismo.
    withdrawal.isOwnedBy(adminId) -> AdminWithdrawalAction.NONE
    withdrawal.estado.code() == "PENDIENTE" -> AdminWithdrawalAction.TAKE
    withdrawal.estado.code() == "EN_PROCESO" -> if (withdrawal.takenByOther(adminId) == null) {
        AdminWithdrawalAction.PAY
    } else {
        AdminWithdrawalAction.TAKEN_BY_OTHER
    }

    else -> AdminWithdrawalAction.NONE
}

internal fun AdminWithdrawalDto.isOwnedBy(adminId: Int?): Boolean =
    adminId != null && persona?.idUsuario == adminId

/** Quién lo está pagando, si no es [adminId]. Dos personas no pueden pagar lo mismo. */
internal fun AdminWithdrawalDto.takenByOther(adminId: Int?): String? =
    atendidoPor?.takeIf { it.idUsuario != adminId }
        ?.let { it.nombreCompleto.ifBlank { "otra persona" } }

internal val AdminWithdrawalDto.personName: String
    get() = persona?.nombreCompleto?.takeIf { it.isNotBlank() } ?: "Persona sin nombre"

internal data class TransferWarning(val title: String, val detail: String)

/** Si falta saber que el retiro es real, tampoco se transfiere. */
internal fun transferWarning(isTest: Boolean?): TransferWarning? = when (isTest) {
    false -> null
    true -> TransferWarning(
        "Retiro de prueba: no transfieras dinero",
        "Este saldo no es real. Si transferís, ese dinero sale de T4KASH y nadie lo repone."
    )

    null -> TransferWarning(
        "No transfieras todavía",
        "El servidor no dijo si este retiro es de prueba. Confirmalo antes de mover dinero."
    )
}

private fun cents(amount: Double): BigDecimal =
    BigDecimal.valueOf(amount).setScale(2, RoundingMode.HALF_UP)

private fun String?.code(): String = orEmpty().trim().uppercase(Locale.ROOT)

private val OPEN_STATES = setOf("PENDIENTE", "EN_PROCESO")
private val CLOSED_STATES = setOf("PAGADO", "CANCELADO", "RECHAZADO")
