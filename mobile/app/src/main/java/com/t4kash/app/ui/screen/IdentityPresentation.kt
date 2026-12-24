package com.t4kash.app.ui.screen

import com.t4kash.app.ui.components.T4StatusLabel
import com.t4kash.app.ui.components.T4StatusTone
import com.t4kash.app.ui.components.humanizeCode
import com.t4kash.app.ui.model.IdentityVerificationStatusDto
import java.util.Locale

/** Lo que la persona puede hacer con su verificación. */
internal enum class IdentityAction(val label: String, val needsConsent: Boolean) {
    START("Comenzar verificación", needsConsent = true),
    CONTINUE("Continuar verificación", needsConsent = false),
    RETRY("Intentar de nuevo", needsConsent = true)
}

/** Estado de la verificación de identidad. `null` es que todavía no se sabe. */
internal fun identityStatusLabel(code: String?): T4StatusLabel = when (code.normalized()) {
    "APROBADA" -> T4StatusLabel("Identidad verificada", T4StatusTone.SUCCESS)
    "NO_INICIADA" -> T4StatusLabel("Identidad sin verificar", T4StatusTone.NEUTRAL)
    "PENDIENTE" -> T4StatusLabel("Verificación sin terminar", T4StatusTone.PENDING)
    "EN_PROCESO" -> T4StatusLabel("Verificación en proceso", T4StatusTone.PENDING)
    "EN_REVISION" -> T4StatusLabel("Identidad en revisión", T4StatusTone.PROGRESS)
    "REQUIERE_ACCION" -> T4StatusLabel("Falta un paso", T4StatusTone.WARNING)
    "RECHAZADA" -> T4StatusLabel("Verificación rechazada", T4StatusTone.DANGER)
    "EXPIRADA", "VENCIDA" -> T4StatusLabel("Verificación vencida", T4StatusTone.WARNING)
    "ABANDONADA" -> T4StatusLabel("Verificación sin terminar", T4StatusTone.WARNING)
    "CANCELADA" -> T4StatusLabel("Verificación cancelada", T4StatusTone.NEUTRAL)
    // Nunca se da por verificada una cuenta con un estado que la app no conoce.
    else -> T4StatusLabel(
        humanizeCode(code, emptyValue = "Estado sin confirmar"),
        T4StatusTone.NEUTRAL
    )
}

/** Explicación del estado. Para uno desconocido usa la que mandó el servidor. */
internal fun identityMessage(status: IdentityVerificationStatusDto): String =
    when (status.estado.normalized()) {
        "APROBADA" -> "Ya podés aceptar trabajos pagados y usar la billetera."
        "NO_INICIADA" -> "Verificá tu identidad para aceptar trabajos y usar la billetera."
        "PENDIENTE" -> "La verificación está lista para que la empecés en Didit."
        "EN_PROCESO" -> "Terminá en Didit los pasos que te faltan."
        "EN_REVISION" -> "Didit está revisando lo que enviaste. No tenés que hacer nada."
        "REQUIERE_ACCION" -> "Didit necesita que completés un paso más."
        "RECHAZADA" -> "No se pudo aprobar tu identidad. Podés intentarlo de nuevo."
        "EXPIRADA", "VENCIDA" -> "La verificación venció. Hacela de nuevo para continuar."
        "ABANDONADA" -> "No terminaste el proceso. Podés retomarlo cuando querás."
        "CANCELADA" -> "La verificación se canceló. Podés iniciar una nueva."
        else -> status.mensaje
    }

/** Botón principal de la verificación, o `null` si solo queda esperar o consultar. */
internal fun identityAction(code: String?): IdentityAction? = when (code.normalized()) {
    "NO_INICIADA" -> IdentityAction.START
    "PENDIENTE", "EN_PROCESO", "REQUIERE_ACCION" -> IdentityAction.CONTINUE
    "RECHAZADA", "EXPIRADA", "VENCIDA", "ABANDONADA", "CANCELADA" -> IdentityAction.RETRY
    else -> null
}

private fun String?.normalized(): String = orEmpty().trim().uppercase(Locale.ROOT)
