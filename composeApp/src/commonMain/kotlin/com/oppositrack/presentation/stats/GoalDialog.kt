package com.oppositrack.presentation.stats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import com.oppositrack.domain.model.TestGoal
import com.oppositrack.domain.model.TestUnit
import com.oppositrack.presentation.theme.Spacing

/**
 * Diálogo para definir el objetivo personal de una prueba (F-02).
 *
 * El objetivo es una marca propia y opcional, distinta del mínimo para
 * aprobar. El campo acepta `mm:ss` o segundos en pruebas de tiempo y la
 * unidad base en el resto. Guardar solo se habilita con un valor válido.
 */
@Composable
internal fun GoalDialog(
    testName: String,
    unit: TestUnit,
    currentGoal: TestGoal?,
    isSaving: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onDismissError: () -> Unit,
    onSave: (Double) -> Unit,
    onDelete: () -> Unit
) {
    var input by remember(testName, currentGoal?.targetValue) {
        mutableStateOf(currentGoal?.let { formatGoalInput(it.targetValue, unit) }.orEmpty())
    }

    val parsed = remember(input, unit) { parseGoalInput(input, unit) }
    val hasInput = input.isNotBlank()
    val isTime = unit == TestUnit.TIME

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        icon = {
            Icon(
                imageVector = Icons.Outlined.Flag,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary
            )
        },
        title = {
            Text(
                text = "Objetivo para $testName",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                Text(
                    text = "Marca personal que quieres alcanzar. Es independiente del mínimo para aprobar.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                currentGoal?.let { goal ->
                    Text(
                        text = "Objetivo actual: ${formatStatValue(goal.targetValue, unit)}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                OutlinedTextField(
                    value = input,
                    onValueChange = { text ->
                        input = text
                        if (error != null) onDismissError()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Marca objetivo") },
                    trailingIcon = {
                        Text(
                            text = goalUnitLabel(unit),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    singleLine = true,
                    enabled = !isSaving,
                    isError = hasInput && parsed == null,
                    supportingText = {
                        Text(
                            text = when {
                                hasInput && parsed == null ->
                                    "Introduce un valor mayor que cero. Ejemplo: ${goalExample(unit)}"
                                isTime && parsed != null ->
                                    "Se guardará como ${formatStatValue(parsed, unit)}"
                                else -> "Ejemplo: ${goalExample(unit)}"
                            },
                            textAlign = TextAlign.Start
                        )
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (isTime) KeyboardType.Text else KeyboardType.Decimal,
                        imeAction = ImeAction.Done
                    )
                )

                if (error != null) {
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                if (currentGoal != null) {
                    TextButton(
                        onClick = onDelete,
                        enabled = !isSaving
                    ) {
                        Text(
                            text = "Eliminar objetivo",
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { parsed?.let(onSave) },
                enabled = parsed != null && !isSaving
            ) {
                Text(if (isSaving) "Guardando…" else "Guardar")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isSaving
            ) {
                Text("Cancelar")
            }
        }
    )
}

/**
 * Ejemplo de marca para cada unidad, usado como ayuda del campo.
 */
private fun goalExample(unit: TestUnit): String = when (unit) {
    TestUnit.TIME -> "1:30 o 90"
    TestUnit.REPETITIONS -> "12"
    TestUnit.DISTANCE -> "3.5"
    TestUnit.CENTIMETERS -> "210"
    TestUnit.POINTS -> "10"
}
