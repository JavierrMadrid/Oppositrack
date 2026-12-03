package com.oppositrack.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.oppositrack.domain.model.Training

/** Texto por defecto del sello cuando todavía no se conoce el nombre del entrenador. */
const val TRAINER_SEAL_DEFAULT_TEXT = "Preparado por tu entrenador"

/**
 * Decide el texto del sello del entrenador para una tarjeta o un detalle.
 *
 * Devuelve `null` cuando el sello no debe mostrarse:
 * - quien mira es el entrenador ([isTrainerView] = true), o
 * - el entrenamiento no es de tipo [com.oppositrack.domain.model.TrainingType.TRAINER_ASSIGNED]
 *   (libres, simulaciones y notas del cliente nunca llevan sello).
 *
 * Si hay [trainerName] se usa "Preparado por <nombre>"; si viene en blanco se
 * mantiene el texto genérico.
 *
 * Es una función pura para poder cubrirla con tests sin Compose.
 */
fun trainerSealText(
    training: Training,
    isTrainerView: Boolean,
    trainerName: String? = null
): String? {
    if (isTrainerView || !training.isTrainerAssigned) return null

    val name = trainerName?.trim()?.takeIf { it.isNotEmpty() }
    return if (name != null) "Preparado por $name" else TRAINER_SEAL_DEFAULT_TEXT
}

/**
 * Sello discreto que acredita que un entrenamiento lo preparó el entrenador.
 * Es solo presentación: el texto se calcula con [trainerSealText].
 */
@Composable
fun TrainerSeal(
    text: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.Verified,
            contentDescription = null,
            modifier = Modifier.size(14.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
