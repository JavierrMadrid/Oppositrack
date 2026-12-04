package com.oppositrack.presentation.training.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.oppositrack.domain.model.Attachment
import com.oppositrack.domain.model.AttachmentType
import com.oppositrack.domain.model.Training
import com.oppositrack.presentation.components.ModernCard
import com.oppositrack.presentation.theme.ButtonShape
import com.oppositrack.presentation.theme.Sizes
import com.oppositrack.presentation.theme.Spacing
import com.oppositrack.presentation.util.MediaKind

/**
 * P-17 · tarjeta de notas de voz y vídeo de la sesión.
 *
 * Lista los adjuntos con autor, tipo y duración. El audio se reproduce dentro
 * de la app; el vídeo, las imágenes y los PDF se abren con la app del sistema
 * usando la URL firmada. Solo el uploader y el entrenador ven el botón de
 * borrar (la RLS es la última palabra).
 */
@Composable
internal fun AttachmentsCard(
    attachments: List<Attachment>,
    authorNames: Map<String, String>,
    training: Training,
    currentUserId: String?,
    canAttach: Boolean,
    isLoading: Boolean,
    isUploading: Boolean,
    uploadingFileName: String?,
    deletingIds: Set<String>,
    playingAttachmentId: String?,
    error: String?,
    onAttach: (MediaKind) -> Unit,
    onPlayAudio: (Attachment) -> Unit,
    onOpen: (Attachment) -> Unit,
    onDelete: (Attachment) -> Unit,
    onDismissError: () -> Unit
) {
    ModernCard {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Mic,
                    contentDescription = null,
                    modifier = Modifier.size(Sizes.iconMedium),
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Adjuntos",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                if (attachments.isNotEmpty()) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = attachments.size.toString(),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            HorizontalDivider()

            when {
                isLoading && attachments.isEmpty() -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(Sizes.iconLarge),
                            strokeWidth = 2.dp
                        )
                    }
                }

                attachments.isEmpty() -> {
                    Text(
                        text = "Aún no hay adjuntos en esta sesión. " +
                            "Añade una nota de voz o un vídeo corto con un consejo o una corrección.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                else -> {
                    attachments.forEachIndexed { index, attachment ->
                        AttachmentRow(
                            attachment = attachment,
                            authorLabel = attachmentAuthorLabel(
                                attachment = attachment,
                                training = training,
                                currentUserId = currentUserId,
                                authorNames = authorNames
                            ),
                            canDelete = canDeleteAttachment(
                                attachment = attachment,
                                training = training,
                                currentUserId = currentUserId
                            ),
                            isDeleting = attachment.id in deletingIds,
                            isPlaying = attachment.id == playingAttachmentId,
                            onPlay = { onPlayAudio(attachment) },
                            onOpen = { onOpen(attachment) },
                            onDelete = { onDelete(attachment) }
                        )
                        if (index < attachments.lastIndex) HorizontalDivider()
                    }
                }
            }

            if (isUploading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Text(
                    text = "Subiendo ${uploadingFileName ?: "archivo"}…",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            error?.let { message ->
                AttachmentError(message = message, onDismiss = onDismissError)
            }

            if (canAttach) {
                HorizontalDivider()
                Text(
                    text = "Añade un audio o un vídeo de hasta 60 segundos.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = { onAttach(MediaKind.AUDIO) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = Sizes.buttonMinHeight),
                    enabled = !isUploading,
                    shape = ButtonShape
                ) {
                    Icon(
                        imageVector = Icons.Default.Mic,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Adjuntar audio")
                }
                OutlinedButton(
                    onClick = { onAttach(MediaKind.VIDEO) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = Sizes.buttonMinHeight),
                    enabled = !isUploading,
                    shape = ButtonShape
                ) {
                    Icon(
                        imageVector = Icons.Default.Videocam,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Adjuntar vídeo")
                }
            }
        }
    }
}

@Composable
private fun AttachmentRow(
    attachment: Attachment,
    authorLabel: String,
    canDelete: Boolean,
    isDeleting: Boolean,
    isPlaying: Boolean,
    onPlay: () -> Unit,
    onOpen: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            modifier = Modifier.size(40.dp),
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.secondaryContainer
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = attachmentIcon(attachment.fileType),
                    contentDescription = null,
                    modifier = Modifier.size(Sizes.iconMedium),
                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = attachment.fileName,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = buildString {
                    append(attachmentTypeLabel(attachment.fileType))
                    attachment.durationSeconds?.let { append(" · ${formatMediaDuration(it)}") }
                    append(" · ")
                    append(authorLabel)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (attachment.fileType == AttachmentType.AUDIO) {
            IconButton(onClick = onPlay) {
                Icon(
                    imageVector = if (isPlaying) Icons.Default.Stop else Icons.Default.PlayArrow,
                    contentDescription = if (isPlaying) {
                        "Detener ${attachment.fileName}"
                    } else {
                        "Reproducir ${attachment.fileName}"
                    },
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        } else {
            IconButton(onClick = onOpen) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                    contentDescription = "Abrir ${attachment.fileName}",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }

        if (canDelete) {
            if (isDeleting) {
                Box(
                    modifier = Modifier.size(Sizes.touchTarget),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(Sizes.iconMedium),
                        strokeWidth = 2.dp
                    )
                }
            } else {
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Eliminar ${attachment.fileName}",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun AttachmentError(message: String, onDismiss: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = MaterialTheme.shapes.small
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = Spacing.md, top = Spacing.sm, bottom = Spacing.sm),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.ErrorOutline,
                contentDescription = null,
                modifier = Modifier.size(Sizes.iconMedium),
                tint = MaterialTheme.colorScheme.onErrorContainer
            )
            Text(
                text = message,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Descartar aviso",
                    tint = MaterialTheme.colorScheme.onErrorContainer
                )
            }
        }
    }
}

private fun attachmentIcon(type: AttachmentType): ImageVector = when (type) {
    AttachmentType.AUDIO -> Icons.Default.Mic
    AttachmentType.VIDEO -> Icons.Default.Videocam
    AttachmentType.IMAGE -> Icons.Default.Image
    AttachmentType.PDF -> Icons.Default.PictureAsPdf
    AttachmentType.OTHER -> Icons.Default.AttachFile
}

private fun attachmentTypeLabel(type: AttachmentType): String = when (type) {
    AttachmentType.AUDIO -> "Nota de voz"
    AttachmentType.VIDEO -> "Vídeo"
    AttachmentType.IMAGE -> "Imagen"
    AttachmentType.PDF -> "PDF"
    AttachmentType.OTHER -> "Archivo"
}

private fun formatMediaDuration(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    return "${safe / 60}:${(safe % 60).toString().padStart(2, '0')}"
}

private fun attachmentAuthorLabel(
    attachment: Attachment,
    training: Training,
    currentUserId: String?,
    authorNames: Map<String, String>
): String {
    if (attachment.uploadedBy == currentUserId) return "Tú"
    authorNames[attachment.uploadedBy]?.let { return it }
    return when (attachment.uploadedBy) {
        training.trainerId -> "Entrenador"
        training.clientId -> "Cliente"
        else -> "Usuario"
    }
}

private fun canDeleteAttachment(
    attachment: Attachment,
    training: Training,
    currentUserId: String?
): Boolean {
    if (currentUserId == null) return false
    if (attachment.uploadedBy == currentUserId) return true
    return currentUserId == training.trainerId
}
