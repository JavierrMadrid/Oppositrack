package com.oppositrack.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.oppositrack.domain.model.Comment
import com.oppositrack.domain.usecase.training.AddCommentUseCase
import com.oppositrack.presentation.theme.ButtonShape
import com.oppositrack.presentation.theme.Sizes
import com.oppositrack.presentation.theme.Spacing
import com.oppositrack.presentation.util.formatCommentDate

/**
 * P-06 · piezas compartidas de los comentarios anclados.
 *
 * Se usan en el detalle de la sesión y en la hoja de comentarios de una marca,
 * para que ambos sitios se lean y se naveguen igual con lector de pantalla.
 */

/** Un comentario: autor, fecha y contenido. */
@Composable
fun CommentItem(
    comment: Comment,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
            .padding(vertical = Spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = initialsOf(comment.authorName),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = comment.authorName,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f, fill = false),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = formatCommentDate(comment.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = comment.content,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

/**
 * Campo de alta de comentario con validación inline.
 *
 * El botón se deshabilita con el texto vacío, mientras se envía o si se supera
 * [AddCommentUseCase.MAX_LENGTH]; el contador y el mensaje de error explican por
 * qué. El envío se anuncia como estado de carga para el lector de pantalla.
 */
@Composable
fun CommentComposer(
    text: String,
    onTextChange: (String) -> Unit,
    onSend: () -> Unit,
    isSending: Boolean,
    error: String?,
    modifier: Modifier = Modifier,
    isEnabled: Boolean = true,
    placeholder: String = "Escribe un comentario…"
) {
    val tooLong = text.length > AddCommentUseCase.MAX_LENGTH

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm)
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = onTextChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Comentario") },
            placeholder = { Text(placeholder) },
            minLines = 1,
            maxLines = 4,
            isError = tooLong || error != null,
            enabled = isEnabled && !isSending,
            supportingText = {
                Text(
                    text = when {
                        tooLong -> "Máximo ${AddCommentUseCase.MAX_LENGTH} caracteres"
                        error != null -> error
                        else -> "${text.length}/${AddCommentUseCase.MAX_LENGTH}"
                    }
                )
            }
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            Button(
                onClick = onSend,
                enabled = isEnabled && !isSending && !tooLong && text.isNotBlank(),
                shape = ButtonShape
            ) {
                if (isSending) {
                    CircularProgressIndicator(
                        modifier = Modifier
                            .size(16.dp)
                            .semantics { contentDescription = "Enviando comentario" },
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(Spacing.sm))
                } else {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = null,
                        modifier = Modifier.size(Sizes.iconSmall)
                    )
                    Spacer(modifier = Modifier.width(Spacing.sm))
                }
                Text(if (isSending) "Enviando…" else "Enviar")
            }
        }
    }
}

/** Iniciales del autor para el avatar (máximo dos letras). */
private fun initialsOf(name: String): String {
    val initials = name
        .trim()
        .split(" ")
        .mapNotNull { it.firstOrNull()?.uppercaseChar() }
        .take(2)
        .joinToString("")
    return initials.ifEmpty { "?" }
}
