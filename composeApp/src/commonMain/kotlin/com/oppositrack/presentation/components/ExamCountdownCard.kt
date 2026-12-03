package com.oppositrack.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.oppositrack.presentation.home.daysUntilExam
import com.oppositrack.presentation.home.examCountdownLabel
import com.oppositrack.presentation.theme.Sizes
import com.oppositrack.presentation.theme.Spacing
import com.oppositrack.presentation.theme.tabular
import com.oppositrack.presentation.util.formatExamDateShort
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock

/**
 * Cuenta atrás hasta la fecha del examen (F-01).
 *
 * Dos formas:
 * - Sin fecha: tarjeta compacta que invita a añadirla (lleva a editar perfil).
 * - Con fecha: fecha formateada, cifra de días restantes y acción "Cambiar".
 *
 * Cuando el examen ya pasó deja de ser una cuenta atrás: el bloque de cifra
 * pasa de [MaterialTheme.colorScheme.primaryContainer] a una superficie neutra
 * para no competir con las acciones primarias de Inicio.
 *
 * @param examDate fecha del examen, o null si el cliente aún no la ha fijado.
 * @param onSetExamDate acción al pulsar la tarjeta vacía (normalmente abrir
 *   editar perfil). Si es null la tarjeta no es clicable.
 * @param onChangeExamDate acción "Cambiar" cuando ya hay fecha.
 * @param today fecha de referencia; se inyecta en tests/maquetas y por defecto
 *   es el día actual del dispositivo.
 */
@Composable
fun ExamCountdownCard(
    examDate: LocalDate?,
    onSetExamDate: (() -> Unit)?,
    onChangeExamDate: (() -> Unit)?,
    modifier: Modifier = Modifier,
    today: LocalDate? = null
) {
    val currentDate = today ?: rememberCurrentLocalDate()

    if (examDate == null) {
        ExamDatePromptCard(
            onClick = onSetExamDate,
            modifier = modifier
        )
    } else {
        ExamDateCountdownContent(
            examDate = examDate,
            daysRemaining = daysUntilExam(currentDate, examDate),
            onChangeExamDate = onChangeExamDate,
            modifier = modifier
        )
    }
}

@Composable
private fun ExamDatePromptCard(
    onClick: (() -> Unit)?,
    modifier: Modifier
) {
    if (onClick != null) {
        ModernCard(onClick = onClick, modifier = modifier) {
            ExamDatePromptRow(showChevron = true)
        }
    } else {
        ModernCard(modifier = modifier) {
            ExamDatePromptRow(showChevron = false)
        }
    }
}

@Composable
private fun ExamDatePromptRow(showChevron: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconCapsule()
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs)
        ) {
            Text(
                text = "Fecha de tu examen",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "Añádela para ver la cuenta atrás",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (showChevron) {
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(Sizes.iconMedium)
            )
        }
    }
}

@Composable
private fun ExamDateCountdownContent(
    examDate: LocalDate,
    daysRemaining: Int,
    onChangeExamDate: (() -> Unit)?,
    modifier: Modifier
) {
    val isPast = daysRemaining < 0

    ModernCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs)
            ) {
                Text(
                    text = "Tu examen",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = formatExamDateShort(examDate),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (onChangeExamDate != null) {
                TextButton(
                    onClick = onChangeExamDate,
                    modifier = Modifier.semantics {
                        contentDescription = "Cambiar fecha de examen"
                    }
                ) {
                    Text("Cambiar")
                }
            }
        }

        Spacer(modifier = Modifier.height(Spacing.md))

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            color = if (isPast) {
                MaterialTheme.colorScheme.surfaceContainerHigh
            } else {
                MaterialTheme.colorScheme.primaryContainer
            },
            contentColor = if (isPast) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onPrimaryContainer
            }
        ) {
            Text(
                text = examCountdownLabel(daysRemaining),
                style = MaterialTheme.typography.headlineSmall.tabular(),
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(
                    horizontal = Spacing.lg,
                    vertical = Spacing.md
                )
            )
        }
    }
}

@Composable
private fun IconCapsule() {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Default.CalendarMonth,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(Sizes.iconMedium)
        )
    }
}

@Composable
private fun rememberCurrentLocalDate(): LocalDate = remember {
    Clock.System.now()
        .toLocalDateTime(TimeZone.currentSystemDefault())
        .date
}
