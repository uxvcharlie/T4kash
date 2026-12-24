package com.t4kash.app.ui.screen

import com.t4kash.app.ui.model.CreateTaskRequest
import com.t4kash.app.ui.model.TaskDto
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** Lo que la persona lleva escrito al publicar o editar. */
internal data class PostTaskForm(
    val title: String = "",
    val description: String = "",
    val budget: String = "",
    val opportunityType: String = STANDARD_TASK_TYPE,
    val modality: String = REMOTE_MODALITY,
    val address: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val applicationDeadline: Long? = null,
    val taskDeadline: Long? = null,
    val categoryId: Int? = null
) {
    val isQuick: Boolean
        get() = opportunityType.equals(QUICK_TASK_TYPE, ignoreCase = true)

    /** Las tareas rápidas son siempre presenciales, sin importar lo elegido antes. */
    val effectiveModality: String
        get() = if (isQuick) IN_PERSON_MODALITY else modality

    val needsLocation: Boolean
        get() = effectiveModality != REMOTE_MODALITY

    val hasLocation: Boolean
        get() = latitude != null && longitude != null
}

/** Los campos con error posible, en el orden en que aparecen en la pantalla. */
internal enum class PostTaskField {
    TITLE,
    DESCRIPTION,
    CATEGORY,
    LOCATION,
    BUDGET,
    APPLICATION_DEADLINE,
    TASK_DEADLINE
}

/** El mensaje de cada campo que impide publicar. Vacío si el formulario está listo. */
internal fun PostTaskForm.errors(now: Long): Map<PostTaskField, String> {
    val errors = mapOf(
        PostTaskField.TITLE to "Escribí un título.".takeIf { title.isBlank() },
        PostTaskField.DESCRIPTION to
            "Contá un poco más: al menos $MIN_TASK_DESCRIPTION_LENGTH caracteres."
                .takeIf { description.trim().length < MIN_TASK_DESCRIPTION_LENGTH },
        PostTaskField.CATEGORY to "Elegí una categoría.".takeIf { categoryId == null },
        PostTaskField.LOCATION to "Marcá dónde es el trabajo."
            .takeIf { needsLocation && !hasLocation },
        PostTaskField.BUDGET to budgetError(),
        PostTaskField.APPLICATION_DEADLINE to applicationDeadlineError(now),
        PostTaskField.TASK_DEADLINE to taskDeadlineError(now)
    )
    return buildMap {
        PostTaskField.entries.forEach { field -> errors[field]?.let { put(field, it) } }
    }
}

private fun PostTaskForm.budgetError(): String? {
    val amount = parseAmount(budget)
    return when {
        budget.isBlank() -> "Escribí cuánto vas a pagar."
        amount == null -> "No entendemos ese monto. Probá con 500 o 500.50."
        amount <= 0.0 -> "Tiene que ser mayor que cero."
        isQuick && amount > MAX_QUICK_TASK_BUDGET ->
            "Una tarea rápida puede pagar hasta C$ 1,000."

        amount > MAX_BUDGET -> "Ese monto es demasiado alto."
        else -> null
    }
}

private fun PostTaskForm.applicationDeadlineError(now: Long): String? = when {
    isQuick -> null
    applicationDeadline == null -> "Elegí hasta cuándo se pueden postular."
    applicationDeadline <= now -> "Esa fecha ya pasó. Elegí una más adelante."
    else -> null
}

private fun PostTaskForm.taskDeadlineError(now: Long): String? = when {
    isQuick -> null
    taskDeadline == null -> "Elegí para cuándo necesitás el trabajo."
    taskDeadline <= (applicationDeadline ?: now) ->
        "Tiene que ser después del cierre de postulaciones."

    else -> null
}

/** El pedido para el backend, o `null` si todavía hay errores. */
internal fun PostTaskForm.toRequest(now: Long): CreateTaskRequest? {
    if (errors(now).isNotEmpty()) return null
    // El backend vuelve a calcular las fechas de una tarea rápida; van para que el pedido
    // sea válido también con un servidor anterior.
    val closesAt = if (isQuick) now + QUICK_TASK_OPEN_MILLIS else applicationDeadline
    val dueAt = if (isQuick) {
        now + QUICK_TASK_OPEN_MILLIS + QUICK_TASK_WORK_MILLIS
    } else {
        taskDeadline
    }
    return CreateTaskRequest(
        titulo = title.trim(),
        descripcion = description.trim(),
        presupuesto = parseAmount(budget) ?: return null,
        fechaLimitePostulacion = closesAt?.let(::nicaraguaApiDate),
        fechaLimite = dueAt?.let(::nicaraguaApiDate),
        idCategoria = categoryId ?: return null,
        tipoOportunidad = opportunityType,
        modalidad = effectiveModality,
        direccionReferencia = address.trim().takeIf { needsLocation && it.isNotEmpty() },
        latitud = latitude.takeIf { needsLocation },
        longitud = longitude.takeIf { needsLocation }
    )
}

internal fun TaskDto.toForm() = PostTaskForm(
    title = titulo,
    description = descripcion,
    budget = amountText(presupuesto),
    opportunityType = tipoOportunidad,
    modality = modalidad?.uppercase(Locale.ROOT)
        ?.let { if (it == "REMOTO") REMOTE_MODALITY else it }
        ?: REMOTE_MODALITY,
    address = direccionReferencia.orEmpty(),
    latitude = latitud,
    longitude = longitud,
    applicationDeadline = nicaraguaMillis(fechaLimitePostulacion),
    taskDeadline = nicaraguaMillis(fechaLimite),
    categoryId = idCategoria
)

/** Lo que cuesta publicar, con las comisiones de las dos partes sumadas. */
internal data class PublishingCost(
    val total: Double,
    val commission: Double,
    val studentReceives: Double
)

/** `null` si todavía no hay un monto con el que calcular. */
internal fun publishingCost(form: PostTaskForm): PublishingCost? {
    val budget = parseAmount(form.budget)?.takeIf { it > 0.0 && it <= MAX_BUDGET } ?: return null
    val quote = quotePayment(budget, cash = form.isQuick)
    return PublishingCost(
        total = quote.total,
        commission = (BigDecimal.valueOf(quote.total) - BigDecimal.valueOf(quote.studentReceives))
            .toDouble(),
        studentReceives = quote.studentReceives
    )
}

/**
 * Lee un monto escrito con coma o con punto. Con los dos signos, el último separa los
 * decimales. Con uno solo seguido de tres cifras separa los miles: `1,500` y `1.500` son
 * mil quinientos, porque un monto no tiene tres decimales.
 */
internal fun parseAmount(text: String): Double? {
    val clean = text.replace("C$", "").filterNot { it.isWhitespace() }
    if (clean.none { it.isDigit() } || clean.any { it !in '0'..'9' && it != ',' && it != '.' }) {
        return null
    }
    val last = clean.lastIndexOfAny(charArrayOf(',', '.'))
    if (last < 0) return clean.toBigDecimalOrNull()?.toDouble()
    val isDecimal = clean.length - last - 1 <= 2 && clean.count { it == clean[last] } == 1
    val whole = if (isDecimal) clean.substring(0, last) else clean
    val decimals = if (isDecimal) clean.substring(last + 1) else ""
    val groups = whole.split(',', '.')
    val hasValidGroups = groups.size == 1 || whole.filterNot { it.isDigit() }.toSet().size == 1 &&
        groups.first().length in 1..3 && !groups.first().startsWith('0') &&
        groups.drop(1).all { it.length == 3 }
    if (!hasValidGroups) return null
    return "${groups.joinToString("").ifEmpty { "0" }}.${decimals.ifEmpty { "0" }}"
        .toBigDecimalOrNull()
        ?.toDouble()
}

/** El monto como lo escribiría la persona, sin `.0` ni notación científica. */
internal fun amountText(amount: Double): String {
    val value = BigDecimal.valueOf(amount).setScale(2, RoundingMode.HALF_UP)
    return if (value.stripTrailingZeros().scale() <= 0) {
        value.toBigInteger().toString()
    } else {
        value.toPlainString()
    }
}

// Las fechas del API no llevan zona y son hora de Nicaragua, esté donde esté el teléfono.
internal val NICARAGUA_TIME_ZONE: TimeZone = TimeZone.getTimeZone("America/Managua")

internal fun nicaraguaMillis(apiDate: String?): Long? {
    val text = apiDate?.take(API_DATE_LENGTH)?.takeIf { it.isNotBlank() } ?: return null
    return runCatching {
        nicaraguaFormat(API_DATE_FORMAT).apply { isLenient = false }.parse(text)?.time
    }.getOrNull()
}

internal fun nicaraguaApiDate(millis: Long): String =
    nicaraguaFormat(API_DATE_FORMAT).format(Date(millis))

internal fun nicaraguaDisplayDate(millis: Long): String =
    nicaraguaFormat("dd/MM/yyyy · HH:mm").format(Date(millis))

private fun nicaraguaFormat(pattern: String) = SimpleDateFormat(pattern, Locale.US).apply {
    timeZone = NICARAGUA_TIME_ZONE
}

/** El borrador en una lista de textos, para que sobreviva al giro y al cierre de la app. */
internal fun PostTaskForm.toSavedList(): List<String> = listOf(
    title,
    description,
    budget,
    opportunityType,
    modality,
    address,
    latitude?.toString().orEmpty(),
    longitude?.toString().orEmpty(),
    applicationDeadline?.toString().orEmpty(),
    taskDeadline?.toString().orEmpty(),
    categoryId?.toString().orEmpty()
)

internal fun restoreForm(saved: List<String>): PostTaskForm = PostTaskForm(
    title = saved[0],
    description = saved[1],
    budget = saved[2],
    opportunityType = saved[3],
    modality = saved[4],
    address = saved[5],
    latitude = saved[6].toDoubleOrNull(),
    longitude = saved[7].toDoubleOrNull(),
    applicationDeadline = saved[8].toLongOrNull(),
    taskDeadline = saved[9].toLongOrNull(),
    categoryId = saved[10].toIntOrNull()
)

internal const val STANDARD_TASK_TYPE = "TAREA"
internal const val REMOTE_MODALITY = "REMOTA"
internal const val IN_PERSON_MODALITY = "PRESENCIAL"
internal val TASK_MODALITIES = listOf(REMOTE_MODALITY, IN_PERSON_MODALITY, "HIBRIDA")

// Los mismos límites que valida el backend. El máximo es lo que cabe en su columna.
internal const val MAX_TASK_TITLE_LENGTH = 150
internal const val MAX_TASK_ADDRESS_LENGTH = 250
private const val MIN_TASK_DESCRIPTION_LENGTH = 20
private const val MAX_QUICK_TASK_BUDGET = 1_000.0
private const val MAX_BUDGET = 99_999_999.99

private const val QUICK_TASK_OPEN_MILLIS = 24 * 60 * 60 * 1000L
internal const val QUICK_TASK_WORK_MILLIS = 3 * 60 * 60 * 1000L
private const val API_DATE_FORMAT = "yyyy-MM-dd'T'HH:mm:ss"
private const val API_DATE_LENGTH = 19
