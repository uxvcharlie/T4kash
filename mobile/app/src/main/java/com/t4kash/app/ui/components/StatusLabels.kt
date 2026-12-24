package com.t4kash.app.ui.components

import androidx.compose.ui.graphics.Color
import com.t4kash.app.ui.theme.T4Amber
import com.t4kash.app.ui.theme.T4AmberContainer
import com.t4kash.app.ui.theme.T4Danger
import com.t4kash.app.ui.theme.T4DangerContainer
import com.t4kash.app.ui.theme.T4Mint
import com.t4kash.app.ui.theme.T4MintDark
import com.t4kash.app.ui.theme.T4OrangeContainer
import com.t4kash.app.ui.theme.T4OrangeText
import com.t4kash.app.ui.theme.T4PrimaryContainer
import com.t4kash.app.ui.theme.T4PrimaryDark
import com.t4kash.app.ui.theme.T4SurfaceVariant
import com.t4kash.app.ui.theme.T4TextMuted
import java.util.Locale

/** Significado de un estado. Cada par de colores cumple AA para texto. */
enum class T4StatusTone(val container: Color, val content: Color) {
    /** Terminó bien o el dinero ya llegó. */
    SUCCESS(T4Mint, T4MintDark),

    /** En marcha, sin nada pendiente del usuario. */
    PROGRESS(T4PrimaryContainer, T4PrimaryDark),

    /** A la espera de alguien. */
    PENDING(T4AmberContainer, T4Amber),

    /** Requiere atención: plazo vencido, disputa. */
    WARNING(T4OrangeContainer, T4OrangeText),

    /** Falló o fue rechazado. */
    DANGER(T4DangerContainer, T4Danger),

    /** Cerrado, cancelado o desconocido. */
    NEUTRAL(T4SurfaceVariant, T4TextMuted)
}

data class T4StatusLabel(
    val text: String,
    val tone: T4StatusTone
)

// Los códigos salen de backend/src/main y los textos son los mismos que usa iOS en
// Core/DomainConstants.swift. Si agregás uno, agregalo en los dos lados.

/** Estado de una tarea (`estadoTarea`). */
fun taskStatusLabel(code: String?): T4StatusLabel = when (code.normalizedCode()) {
    "PUBLICADA" -> T4StatusLabel("Publicada", T4StatusTone.PROGRESS)
    "ASIGNADA" -> T4StatusLabel("Asignada", T4StatusTone.SUCCESS)
    "CERRADA" -> T4StatusLabel("Cerrada", T4StatusTone.NEUTRAL)
    "CANCELADA" -> T4StatusLabel("Cancelada", T4StatusTone.NEUTRAL)
    else -> unknownStatus(code)
}

/**
 * Estado de un trabajo asignado (`estadoTrabajo`). Con [overdue] en `true`, un trabajo
 * en proceso se muestra con el plazo vencido.
 */
fun jobStatusLabel(
    code: String?,
    overdue: Boolean = false
): T4StatusLabel = when (code.normalizedCode()) {
    "PENDIENTE_PAGO" -> T4StatusLabel("Pendiente de pago", T4StatusTone.PENDING)
    "EN_PROCESO" -> if (overdue) {
        T4StatusLabel("Plazo vencido", T4StatusTone.WARNING)
    } else {
        T4StatusLabel("En proceso", T4StatusTone.PROGRESS)
    }
    "PAGO_EFECTIVO_PENDIENTE" -> T4StatusLabel("Efectivo por confirmar", T4StatusTone.PENDING)
    "FINALIZADO" -> T4StatusLabel("Finalizado", T4StatusTone.SUCCESS)
    "CANCELADO" -> T4StatusLabel("Cancelado", T4StatusTone.NEUTRAL)
    "CANCELADO_DISPUTA" -> T4StatusLabel("Cancelado por disputa", T4StatusTone.NEUTRAL)
    else -> unknownStatus(code)
}

/** Estado de un pago (`estadoPago`). */
fun paymentStatusLabel(code: String?): T4StatusLabel = when (code.normalizedCode()) {
    "PENDIENTE_PAGO" -> T4StatusLabel("Pendiente de pago", T4StatusTone.PENDING)
    "PAGO_REGISTRADO" -> T4StatusLabel("Pago registrado", T4StatusTone.PROGRESS)
    "PAGO_EN_VERIFICACION" -> T4StatusLabel("Pago en verificación", T4StatusTone.PROGRESS)
    "FONDOS_RETENIDOS" -> T4StatusLabel("Fondos retenidos", T4StatusTone.PROGRESS)
    "PAGO_LIBERADO" -> T4StatusLabel("Pago liberado", T4StatusTone.SUCCESS)
    "PAGO_EXTERNO_PENDIENTE" -> T4StatusLabel("Efectivo pendiente", T4StatusTone.PENDING)
    "PAGO_EXTERNO_CONFIRMADO" -> T4StatusLabel("Efectivo confirmado", T4StatusTone.SUCCESS)
    "PAGO_FALLIDO" -> T4StatusLabel("Pago fallido", T4StatusTone.DANGER)
    "PAGO_CANCELADO" -> T4StatusLabel("Pago cancelado", T4StatusTone.NEUTRAL)
    "PAGO_EXPIRADO" -> T4StatusLabel("Pago expirado", T4StatusTone.WARNING)
    "PAGO_REVOCADO" -> T4StatusLabel("Pago revocado", T4StatusTone.DANGER)
    "EN_DISPUTA" -> T4StatusLabel("En disputa", T4StatusTone.WARNING)
    "REEMBOLSADO" -> T4StatusLabel("Reembolsado", T4StatusTone.NEUTRAL)
    "CANCELADO" -> T4StatusLabel("Cancelado", T4StatusTone.NEUTRAL)
    else -> unknownStatus(code)
}

/** Estado de una postulación (`estadoPostulacion`). */
fun applicationStatusLabel(code: String?): T4StatusLabel = when (code.normalizedCode()) {
    "PENDIENTE" -> T4StatusLabel("Pendiente", T4StatusTone.PENDING)
    "ACEPTADA" -> T4StatusLabel("Aceptada", T4StatusTone.SUCCESS)
    "RECHAZADA" -> T4StatusLabel("Rechazada", T4StatusTone.DANGER)
    "RETIRADA" -> T4StatusLabel("Retirada", T4StatusTone.NEUTRAL)
    "CANCELADA_TAREA" -> T4StatusLabel("Tarea cancelada", T4StatusTone.NEUTRAL)
    "CANCELADA_LIMITE" ->
        T4StatusLabel("Cancelada por límite de trabajos", T4StatusTone.NEUTRAL)
    else -> unknownStatus(code)
}

/** Estado de una entrega (`estadoEntrega`). */
fun deliveryStatusLabel(code: String?): T4StatusLabel = when (code.normalizedCode()) {
    "ENVIADA" -> T4StatusLabel("Enviada", T4StatusTone.PROGRESS)
    "APROBADA" -> T4StatusLabel("Aprobada", T4StatusTone.SUCCESS)
    "CAMBIOS_SOLICITADOS" -> T4StatusLabel("Cambios solicitados", T4StatusTone.WARNING)
    else -> unknownStatus(code)
}

/** Estado de una disputa (`estadoDisputa`). */
fun disputeStatusLabel(code: String?): T4StatusLabel = when (code.normalizedCode()) {
    "ABIERTA" -> T4StatusLabel("Abierta", T4StatusTone.WARNING)
    "NEGOCIACION" -> T4StatusLabel("En negociación", T4StatusTone.PROGRESS)
    "ESPERANDO_EVIDENCIA" -> T4StatusLabel("Esperando evidencia", T4StatusTone.PENDING)
    "EN_REVISION" -> T4StatusLabel("En revisión", T4StatusTone.PROGRESS)
    "RESUELTA_ESTUDIANTE" ->
        T4StatusLabel("Resuelta a favor del estudiante", T4StatusTone.NEUTRAL)
    "RESUELTA_CLIENTE" -> T4StatusLabel("Resuelta a favor del cliente", T4StatusTone.NEUTRAL)
    else -> unknownStatus(code)
}

/** Estado de un reembolso (`estadoReembolso`). */
fun refundStatusLabel(code: String?): T4StatusLabel = when (code.normalizedCode()) {
    "PENDIENTE" -> T4StatusLabel("Reembolso pendiente", T4StatusTone.PENDING)
    "CONFIRMADO" -> T4StatusLabel("Reembolso confirmado", T4StatusTone.SUCCESS)
    else -> unknownStatus(code)
}

/** Tipo de movimiento de la billetera (`tipoMovimiento`). */
fun movementTypeLabel(code: String?): String = when (code.normalizedCode()) {
    "PAGO_CREADO" -> "Pago creado"
    "FONDOS_RETENIDOS" -> "Fondos retenidos"
    "PAGO_LIBERADO" -> "Pago liberado"
    "PAGO_EFECTIVO_CONFIRMADO" -> "Efectivo confirmado"
    "DISPUTA_ABIERTA" -> "Disputa abierta"
    "PAGO_LIBERADO_DISPUTA" -> "Pago liberado por disputa"
    "REEMBOLSO_CONFIRMADO" -> "Reembolso confirmado"
    "PAGO_CANCELADO" -> "Pago cancelado"
    "COBRO_DUPLICADO" -> "Cobro duplicado"
    "COBRO_TRAS_CANCELACION" -> "Cobro de un trabajo cancelado"
    else -> humanizeCode(code, emptyValue = "Movimiento de pago")
}

/** Modalidad de una tarea (`modalidad`). */
fun modalityLabel(code: String?): String = when (code.normalizedCode()) {
    "REMOTA", "REMOTO" -> "Remota"
    "PRESENCIAL" -> "Presencial"
    "HIBRIDA" -> "Híbrida"
    else -> humanizeCode(code, emptyValue = "Sin definir")
}

/** Tipo de oportunidad (`tipoOportunidad`). */
fun opportunityTypeLabel(code: String?): String = when (code.normalizedCode()) {
    "TAREA" -> "Oportunidad"
    "RAPIDA" -> "Tarea rápida"
    else -> humanizeCode(code, emptyValue = "Oportunidad")
}

/** Método de pago (`metodoPago`). */
fun paymentMethodLabel(code: String?): String = when (code.normalizedCode()) {
    "PAGADITO" -> "Pago protegido"
    "EFECTIVO" -> "Efectivo"
    else -> humanizeCode(code, emptyValue = "Sin definir")
}

/** Convierte un código sin etiqueta propia en texto legible: `EN_ESPERA` queda "En espera". */
fun humanizeCode(code: String?, emptyValue: String): String {
    return code.normalizedCode()
        .lowercase(Locale.ROOT)
        .split('_')
        .filter { it.isNotBlank() }
        .joinToString(" ")
        .replaceFirstChar { it.uppercase(Locale.ROOT) }
        .ifBlank { emptyValue }
}

private fun unknownStatus(code: String?) = T4StatusLabel(
    text = humanizeCode(code, emptyValue = "Sin estado"),
    tone = T4StatusTone.NEUTRAL
)

private fun String?.normalizedCode(): String = orEmpty().trim().uppercase(Locale.ROOT)
