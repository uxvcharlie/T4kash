package com.t4kash.app.ui.screen

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import com.t4kash.app.ui.components.SearchableSelectionDialog
import com.t4kash.app.ui.components.SelectionOption
import com.t4kash.app.ui.components.T4Amount
import com.t4kash.app.ui.components.T4CommissionBreakdown
import com.t4kash.app.ui.components.T4FilterChip
import com.t4kash.app.ui.components.T4InfoRow
import com.t4kash.app.ui.components.T4SecondaryButton
import com.t4kash.app.ui.components.T4TextField
import com.t4kash.app.ui.components.modalityLabel
import com.t4kash.app.ui.components.opportunityTypeLabel
import com.t4kash.app.ui.formatNioCurrency
import com.t4kash.app.ui.model.CategoryDto
import com.t4kash.app.ui.theme.T4Spacing
import com.t4kash.app.ui.theme.T4Text
import java.util.Calendar

/** Adónde llevar a la persona cuando un campo tiene un error. */
internal class PostTaskTargets {
    private val focus = TEXT_FIELDS.associateWith { FocusRequester() }
    private val places = PostTaskField.entries.associateWith { BringIntoViewRequester() }

    fun modifier(field: PostTaskField): Modifier {
        val place = Modifier.bringIntoViewRequester(places.getValue(field))
        return focus[field]?.let { place.focusRequester(it) } ?: place
    }

    suspend fun show(field: PostTaskField) {
        focus[field]?.requestFocus()
        places.getValue(field).bringIntoView()
    }

    private companion object {
        val TEXT_FIELDS =
            listOf(PostTaskField.TITLE, PostTaskField.DESCRIPTION, PostTaskField.BUDGET)
    }
}

@Composable
internal fun TaskTypeSection(
    form: PostTaskForm,
    enabled: Boolean,
    onChange: (PostTaskForm) -> Unit
) {
    SectionCard(title = "Qué vas a publicar") {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(T4Spacing.xs)) {
            listOf(STANDARD_TASK_TYPE, QUICK_TASK_TYPE).forEach { type ->
                T4FilterChip(
                    label = opportunityTypeLabel(type),
                    selected = form.opportunityType == type,
                    onClick = { onChange(form.copy(opportunityType = type)) },
                    enabled = enabled
                )
            }
        }
        SupportingText(
            if (form.isQuick) {
                "La toma el primer estudiante que la vea cerca, sin postulaciones. Queda " +
                    "disponible 24 horas y, una vez tomada, hay 3 horas para hacerla."
            } else {
                "Los estudiantes se postulan y vos elegís con quién trabajar."
            }
        )
    }
}

@Composable
internal fun TaskDescriptionSection(
    form: PostTaskForm,
    errors: Map<PostTaskField, String>,
    targets: PostTaskTargets,
    categories: List<CategoryDto>,
    isLoadingCategories: Boolean,
    enabled: Boolean,
    onRetryCategories: () -> Unit,
    onChange: (PostTaskForm) -> Unit
) {
    var showCategories by rememberSaveable { mutableStateOf(false) }
    if (showCategories) {
        SearchableSelectionDialog(
            title = "Elegí una categoría",
            options = categories.map { SelectionOption(it.idCategoria, it.nombreCategoria) },
            selectedId = form.categoryId,
            onDismiss = { showCategories = false },
            onSelected = { onChange(form.copy(categoryId = it)) }
        )
    }
    SectionCard(title = "Contá qué necesitás") {
        T4TextField(
            value = form.title,
            onValueChange = { onChange(form.copy(title = it)) },
            label = "Título",
            modifier = targets.modifier(PostTaskField.TITLE),
            error = errors[PostTaskField.TITLE],
            maxLength = MAX_TASK_TITLE_LENGTH,
            enabled = enabled,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Next
            )
        )
        T4TextField(
            value = form.description,
            onValueChange = { onChange(form.copy(description = it)) },
            label = "Descripción",
            modifier = targets.modifier(PostTaskField.DESCRIPTION),
            helper = "Qué hay que hacer y qué esperás recibir.",
            error = errors[PostTaskField.DESCRIPTION],
            enabled = enabled,
            singleLine = false,
            minLines = 4,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences
            )
        )
        FieldLabel("Categoría", targets.modifier(PostTaskField.CATEGORY))
        if (categories.isEmpty() && !isLoadingCategories) {
            ActionError("No pudimos cargar las categorías.")
            T4SecondaryButton(
                text = "Reintentar",
                onClick = onRetryCategories,
                leadingIcon = Icons.Filled.Refresh
            )
        } else {
            T4SecondaryButton(
                text = categories.firstOrNull { it.idCategoria == form.categoryId }
                    ?.nombreCategoria
                    ?: "Elegir categoría",
                onClick = { showCategories = true },
                modifier = Modifier.fillMaxWidth(),
                enabled = enabled,
                loading = categories.isEmpty(),
                loadingText = "Cargando categorías…",
                leadingIcon = Icons.Filled.Category
            )
        }
        errors[PostTaskField.CATEGORY]?.let { ActionError(it) }
    }
}

@Composable
internal fun TaskPlaceSection(
    form: PostTaskForm,
    errors: Map<PostTaskField, String>,
    targets: PostTaskTargets,
    enabled: Boolean,
    onChange: (PostTaskForm) -> Unit
) {
    SectionCard(title = "Dónde se hace") {
        if (form.isQuick) {
            SupportingText("Las tareas rápidas son presenciales.")
        } else {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(T4Spacing.xs)) {
                TASK_MODALITIES.forEach { modality ->
                    T4FilterChip(
                        label = modalityLabel(modality),
                        selected = form.modality == modality,
                        onClick = { onChange(form.copy(modality = modality)) },
                        enabled = enabled
                    )
                }
            }
        }
        if (form.needsLocation) {
            TaskLocationFields(form, errors, targets, enabled, onChange)
        }
    }
}

@Composable
private fun TaskLocationFields(
    form: PostTaskForm,
    errors: Map<PostTaskField, String>,
    targets: PostTaskTargets,
    enabled: Boolean,
    onChange: (PostTaskForm) -> Unit
) {
    val context = LocalContext.current
    var isCapturing by rememberSaveable { mutableStateOf(false) }
    var showPicker by rememberSaveable { mutableStateOf(false) }
    val access = rememberLocationAccess()
    val position = rememberPhoneLocation(isCapturing && access.isGranted).usablePosition
    val isLate = rememberIsLocationLate(isCapturing && access.isGranted && position == null)

    LaunchedEffect(isCapturing, position) {
        if (isCapturing && position != null) {
            isCapturing = false
            onChange(form.copy(latitude = position.latitude, longitude = position.longitude))
        }
    }
    if (showPicker) {
        TaskLocationPickerDialog(
            initialLatitude = form.latitude,
            initialLongitude = form.longitude,
            onDismiss = { showPicker = false },
            onLocationSelected = { latitude, longitude ->
                showPicker = false
                isCapturing = false
                onChange(form.copy(latitude = latitude, longitude = longitude))
            }
        )
    }

    SupportingText(
        if (form.hasLocation) {
            "Lugar marcado. Los demás ven solo la zona; el punto exacto lo ve quien haga el " +
                "trabajo."
        } else {
            "Marcá el lugar para que aparezca en el mapa."
        },
        targets.modifier(PostTaskField.LOCATION)
    )
    T4SecondaryButton(
        text = if (form.hasLocation) "Cambiar el lugar en el mapa" else "Marcar en el mapa",
        onClick = { showPicker = true },
        modifier = Modifier.fillMaxWidth(),
        enabled = enabled,
        leadingIcon = Icons.Filled.Map
    )
    T4SecondaryButton(
        text = if (isLate) "Revisar la ubicación del teléfono" else "Usar mi ubicación actual",
        onClick = {
            if (isLate) {
                context.openLocationSettings()
            } else {
                isCapturing = true
                if (!access.isGranted) access.request()
            }
        },
        modifier = Modifier.fillMaxWidth(),
        enabled = enabled,
        loading = isCapturing && access.isGranted && !isLate,
        loadingText = "Buscando tu ubicación…",
        leadingIcon = Icons.Filled.MyLocation
    )
    when {
        isLate -> ActionError("No encontramos tu ubicación. También podés marcarla en el mapa.")
        isCapturing && !access.isGranted ->
            ActionError("Sin el permiso de ubicación, marcá el lugar en el mapa.")

        else -> errors[PostTaskField.LOCATION]?.let { ActionError(it) }
    }
    T4TextField(
        value = form.address,
        onValueChange = { onChange(form.copy(address = it)) },
        label = "Dirección o referencia (opcional)",
        helper = "Por ejemplo: del portón principal, una cuadra al sur.",
        maxLength = MAX_TASK_ADDRESS_LENGTH,
        enabled = enabled,
        singleLine = false,
        maxLines = 3
    )
}

@Composable
internal fun TaskBudgetSection(
    form: PostTaskForm,
    errors: Map<PostTaskField, String>,
    targets: PostTaskTargets,
    enabled: Boolean,
    onChange: (PostTaskForm) -> Unit
) {
    SectionCard(title = "Cuánto vas a pagar") {
        T4TextField(
            value = form.budget,
            onValueChange = { onChange(form.copy(budget = it)) },
            label = "Presupuesto (C$)",
            modifier = targets.modifier(PostTaskField.BUDGET),
            error = errors[PostTaskField.BUDGET],
            enabled = enabled,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Decimal,
                imeAction = ImeAction.Done
            )
        )
        val cost = publishingCost(form)
        when {
            cost == null -> SupportingText("Escribí un monto y te mostramos el total.")
            form.isQuick -> {
                T4InfoRow(label = "Pagás en efectivo") { T4Amount(cost.total) }
                SupportingText(
                    "Sin comisión. Pagás en persona al terminar: T4KASH no guarda ni protege " +
                        "ese dinero."
                )
            }

            else -> {
                T4CommissionBreakdown(
                    total = cost.total,
                    commission = cost.commission,
                    net = cost.studentReceives,
                    totalLabel = "Vas a pagar en total"
                )
                val budget = formatNioCurrency(parseAmount(form.budget) ?: 0.0)
                SupportingText(
                    "Pagás cuando elegís a alguien. Si aceptás otra propuesta, el total " +
                        "cambia." +
                        if (form.effectiveModality == IN_PERSON_MODALITY) {
                            " En efectivo son $budget, sin comisión."
                        } else {
                            ""
                        }
                )
            }
        }
    }
}

@Composable
internal fun TaskDatesSection(
    form: PostTaskForm,
    errors: Map<PostTaskField, String>,
    targets: PostTaskTargets,
    enabled: Boolean,
    onChange: (PostTaskForm) -> Unit
) {
    if (form.isQuick) return
    val context = LocalContext.current
    SectionCard(title = "Fechas") {
        DateField(
            label = "Se pueden postular hasta",
            millis = form.applicationDeadline,
            error = errors[PostTaskField.APPLICATION_DEADLINE],
            enabled = enabled,
            modifier = targets.modifier(PostTaskField.APPLICATION_DEADLINE)
        ) {
            context.pickNicaraguaDateTime(form.applicationDeadline, System.currentTimeMillis()) {
                onChange(form.copy(applicationDeadline = it))
            }
        }
        DateField(
            label = "Lo necesitás para",
            millis = form.taskDeadline,
            error = errors[PostTaskField.TASK_DEADLINE],
            enabled = enabled,
            modifier = targets.modifier(PostTaskField.TASK_DEADLINE)
        ) {
            context.pickNicaraguaDateTime(
                form.taskDeadline,
                maxOf(form.applicationDeadline ?: 0L, System.currentTimeMillis())
            ) { onChange(form.copy(taskDeadline = it)) }
        }
        SupportingText("Hora de Nicaragua.")
    }
}

@Composable
private fun DateField(
    label: String,
    millis: Long?,
    error: String?,
    enabled: Boolean,
    modifier: Modifier,
    onClick: () -> Unit
) {
    FieldLabel(label, modifier)
    T4SecondaryButton(
        text = millis?.let(::nicaraguaDisplayDate) ?: "Elegir fecha y hora",
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        enabled = enabled,
        leadingIcon = Icons.Filled.CalendarMonth
    )
    error?.let { ActionError(it) }
}

@Composable
private fun FieldLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier,
        style = MaterialTheme.typography.titleSmall,
        color = T4Text
    )
}

/** Pide día y hora de Nicaragua, aunque el teléfono esté en otra zona. */
private fun Context.pickNicaraguaDateTime(
    current: Long?,
    minimum: Long,
    onPicked: (Long) -> Unit
) {
    val start = Calendar.getInstance(NICARAGUA_TIME_ZONE).apply {
        timeInMillis = current?.takeIf { it > minimum } ?: (minimum + ONE_HOUR_MILLIS)
    }
    val firstDay = Calendar.getInstance(NICARAGUA_TIME_ZONE).apply { timeInMillis = minimum }
    DatePickerDialog(
        this,
        { _, year, month, day ->
            TimePickerDialog(
                this,
                { _, hour, minute ->
                    val picked = Calendar.getInstance(NICARAGUA_TIME_ZONE).apply {
                        clear()
                        set(year, month, day, hour, minute)
                    }
                    onPicked(picked.timeInMillis)
                },
                start.get(Calendar.HOUR_OF_DAY),
                start.get(Calendar.MINUTE),
                DateFormat.is24HourFormat(this)
            ).show()
        },
        start.get(Calendar.YEAR),
        start.get(Calendar.MONTH),
        start.get(Calendar.DAY_OF_MONTH)
    ).apply {
        // El calendario de Android compara en la zona del teléfono, no en la de Nicaragua.
        datePicker.minDate = Calendar.getInstance().apply {
            clear()
            set(
                firstDay.get(Calendar.YEAR),
                firstDay.get(Calendar.MONTH),
                firstDay.get(Calendar.DAY_OF_MONTH)
            )
        }.timeInMillis
        show()
    }
}

private const val ONE_HOUR_MILLIS = 3_600_000L
