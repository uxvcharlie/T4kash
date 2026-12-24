package com.t4kash.app.ui

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

/*
 * Fechas de lo que va pasando: mensajes, avisos y publicaciones. El backend las manda sin
 * zona y en hora de Nicaragua; acá se muestran en la hora del teléfono.
 */

private val API_ZONE: TimeZone = TimeZone.getTimeZone("America/Managua")
private val SPANISH = Locale("es", "NI")

/** Momento exacto de una fecha del backend, o `null` si no se entiende. */
fun apiInstant(value: String?): Date? {
    val normalized = value?.trim()?.substringBefore('.') ?: return null
    // El backend omite los segundos cuando son cero.
    return listOf("yyyy-MM-dd'T'HH:mm:ss", "yyyy-MM-dd'T'HH:mm").firstNotNullOfOrNull { pattern ->
        runCatching {
            SimpleDateFormat(pattern, Locale.US).apply {
                isLenient = false
                timeZone = API_ZONE
            }.parse(normalized)
        }.getOrNull()
    }
}

/** Hora de un mensaje: "15:04". Vacío si la fecha no se entiende. */
fun messageTime(value: String?, zone: TimeZone = TimeZone.getDefault()): String =
    apiInstant(value)?.format("HH:mm", zone).orEmpty()

/** Título de un día de conversación: "Hoy", "Ayer", "lunes 21 de diciembre". */
fun messageDayLabel(
    value: String?,
    now: Date = Date(),
    zone: TimeZone = TimeZone.getDefault()
): String {
    val date = apiInstant(value) ?: return "Fecha desconocida"
    return when (daysBetween(date, now, zone)) {
        0L -> "Hoy"
        1L -> "Ayer"
        else -> date.format(
            if (date.year(zone) == now.year(zone)) "EEEE d 'de' MMMM" else "d 'de' MMMM 'de' yyyy",
            zone
        ).replaceFirstChar { it.uppercase(SPANISH) }
    }
}

/** Fecha corta para una lista: la hora si es de hoy, si no "Ayer", "21/12" o "21/12/2025". */
fun activityStamp(
    value: String?,
    now: Date = Date(),
    zone: TimeZone = TimeZone.getDefault()
): String {
    val date = apiInstant(value) ?: return ""
    return when (daysBetween(date, now, zone)) {
        0L -> date.format("HH:mm", zone)
        1L -> "Ayer"
        else -> date.format(
            if (date.year(zone) == now.year(zone)) "dd/MM" else "dd/MM/yyyy",
            zone
        )
    }
}

/** Antigüedad de una publicación o comentario: "Hace 5 min", "Hace 3 h", "Ayer", "21/12". */
fun relativeTime(
    value: String?,
    now: Date = Date(),
    zone: TimeZone = TimeZone.getDefault()
): String {
    val date = apiInstant(value) ?: return ""
    val elapsed = (now.time - date.time).coerceAtLeast(0)
    val minutes = TimeUnit.MILLISECONDS.toMinutes(elapsed)
    return when {
        minutes < 1 -> "Ahora"
        minutes < 60 -> "Hace $minutes min"
        minutes < 24 * 60 -> "Hace ${minutes / 60} h"
        else -> activityStamp(value, now, zone)
    }
}

/** Mes y año: "Diciembre de 2026". Para fechas donde el día y la hora sobran. */
fun monthAndYear(value: String?, zone: TimeZone = TimeZone.getDefault()): String =
    apiInstant(value)
        ?.format("MMMM 'de' yyyy", zone)
        ?.replaceFirstChar { it.uppercase(SPANISH) }
        ?: "Sin dato"

/** `true` si las dos fechas caen en el mismo día del teléfono. */
fun isSameLocalDay(
    first: String?,
    second: String?,
    zone: TimeZone = TimeZone.getDefault()
): Boolean {
    val firstDate = apiInstant(first) ?: return false
    val secondDate = apiInstant(second) ?: return false
    return daysBetween(firstDate, secondDate, zone) == 0L
}

private fun Date.format(pattern: String, zone: TimeZone): String =
    SimpleDateFormat(pattern, SPANISH).apply { timeZone = zone }.format(this)

private fun Date.year(zone: TimeZone): Int = calendar(zone).get(Calendar.YEAR)

/** Días de calendario entre las dos fechas: de las 23:59 a las 00:01 hay uno. */
private fun daysBetween(from: Date, to: Date, zone: TimeZone): Long =
    to.localDay(zone) - from.localDay(zone)

private fun Date.localDay(zone: TimeZone): Long =
    Math.floorDiv(time + zone.getOffset(time), TimeUnit.DAYS.toMillis(1))

private fun Date.calendar(zone: TimeZone): Calendar =
    Calendar.getInstance(zone).apply { time = this@calendar }
