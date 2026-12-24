package com.t4kash.app.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.t4kash.app.ui.components.T4PrimaryButton
import com.t4kash.app.ui.components.T4SecondaryButton
import com.t4kash.app.ui.components.T4StatusPill
import com.t4kash.app.ui.components.T4TextField
import com.t4kash.app.ui.components.deliveryStatusLabel
import com.t4kash.app.ui.formatApiDateTime
import com.t4kash.app.ui.model.AttachmentDto
import com.t4kash.app.ui.model.DeliveryDto
import com.t4kash.app.ui.model.PendingAttachment
import com.t4kash.app.ui.theme.T4Size
import com.t4kash.app.ui.theme.T4Spacing
import com.t4kash.app.ui.theme.T4Text
import com.t4kash.app.ui.theme.T4TextMuted

/** Los campos los guarda la pantalla: en una lista, lo que no se ve se olvida. */
@Composable
internal fun DeliveryForm(
    description: String,
    onDescriptionChange: (String) -> Unit,
    attachments: List<PendingAttachment>,
    onAttachmentsChange: (List<PendingAttachment>) -> Unit,
    isSending: Boolean,
    serverError: String?,
    onSubmit: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    var descriptionError by remember { mutableStateOf<String?>(null) }
    var attachmentError by remember { mutableStateOf<String?>(null) }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(T4Spacing.sm)
    ) {
        SectionCard(title = "Tu entrega") {
            T4TextField(
                value = description,
                onValueChange = {
                    onDescriptionChange(it)
                    descriptionError = null
                },
                label = "¿Qué estás entregando?",
                helper = "Contá el resultado o pegá el enlace.",
                error = descriptionError,
                maxLength = MAX_DELIVERY_LENGTH,
                enabled = !isSending,
                singleLine = false,
                minLines = 4,
                maxLines = 7
            )
        }
        AttachmentPickerSection(
            attachments = attachments,
            onAttachmentsChange = {
                onAttachmentsChange(it)
                attachmentError = null
            },
            onError = { attachmentError = it },
            enabled = !isSending,
            title = "Archivos de la entrega"
        )
        (attachmentError ?: serverError)?.let { ActionError(it) }
        T4PrimaryButton(
            text = "Enviar entrega",
            onClick = {
                if (description.trim().length < MIN_DELIVERY_LENGTH) {
                    descriptionError = "Escribí al menos $MIN_DELIVERY_LENGTH caracteres."
                } else {
                    onSubmit()
                }
            },
            modifier = Modifier.fillMaxWidth(),
            loading = isSending,
            loadingText = "Enviando…"
        )
        TextButton(
            onClick = onCancel,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = T4Size.touchTarget),
            enabled = !isSending
        ) {
            Text("Ahora no")
        }
    }
}

@Composable
internal fun DeliveryCard(
    delivery: DeliveryDto,
    title: String,
    currentUserId: Int?,
    canReview: Boolean,
    canComment: Boolean,
    isApproving: Boolean,
    isReviewing: Boolean,
    isCommenting: Boolean,
    attachments: List<AttachmentDto>,
    onApprove: () -> Unit,
    onRequestChanges: () -> Unit,
    onComment: () -> Unit,
    modifier: Modifier = Modifier
) {
    SectionCard(modifier = modifier, title = title) {
        T4StatusPill(deliveryStatusLabel(delivery.estadoEntrega))
        Text(
            text = "Enviada el ${formatApiDateTime(delivery.fechaEntrega)}",
            style = MaterialTheme.typography.bodySmall,
            color = T4TextMuted
        )
        Text(
            text = delivery.descripcionEntrega,
            style = MaterialTheme.typography.bodyMedium,
            color = T4Text
        )
        attachments.forEach { StoredAttachmentRow(attachment = it) }

        delivery.revisiones.lastOrNull { !it.observacion.isNullOrBlank() }?.let { review ->
            DeliveryNote(
                author = "Cambios que pidió el cliente",
                text = review.observacion.orEmpty(),
                date = review.fechaRevision
            )
        }
        delivery.comentarios.forEach { comment ->
            DeliveryNote(
                author = when {
                    comment.idUsuario == currentUserId -> "Vos"
                    comment.tipoComentario.equals("ESTUDIANTE", ignoreCase = true) ->
                        "Estudiante"

                    else -> "Cliente"
                },
                text = comment.comentario,
                date = comment.fechaComentario
            )
        }

        if (canReview) {
            // La acción principal está arriba, en el estado: acá son dos opciones iguales.
            T4SecondaryButton(
                text = "Aprobar entrega",
                onClick = onApprove,
                modifier = Modifier.fillMaxWidth(),
                enabled = !isReviewing,
                loading = isApproving,
                loadingText = "Aprobando…"
            )
            T4SecondaryButton(
                text = "Pedir cambios",
                onClick = onRequestChanges,
                modifier = Modifier.fillMaxWidth(),
                enabled = !isApproving,
                loading = isReviewing,
                loadingText = "Enviando…"
            )
        }
        if (canComment) {
            TextButton(
                onClick = onComment,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = T4Size.touchTarget),
                enabled = !isCommenting
            ) {
                Icon(
                    imageVector = Icons.Filled.ChatBubbleOutline,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(T4Spacing.xs))
                Text(if (isCommenting) "Enviando…" else "Agregar comentario")
            }
        }
    }
}

@Composable
private fun DeliveryNote(author: String, text: String, date: String) {
    Column(modifier = Modifier.semantics(mergeDescendants = true) {}) {
        Text(
            text = author,
            style = MaterialTheme.typography.labelLarge,
            color = T4Text
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = T4Text
        )
        Text(
            text = formatApiDateTime(date),
            style = MaterialTheme.typography.bodySmall,
            color = T4TextMuted
        )
    }
}

private const val MIN_DELIVERY_LENGTH = 10
private const val MAX_DELIVERY_LENGTH = 1000
