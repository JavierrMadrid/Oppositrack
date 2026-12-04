package com.oppositrack.presentation.stats

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import com.oppositrack.domain.model.TestGoal
import com.oppositrack.domain.model.TestUnit
import com.oppositrack.presentation.components.AppDialog
import com.oppositrack.presentation.components.AppDialogAction
import com.oppositrack.presentation.components.AppTextField
import com.oppositrack.presentation.components.FormError

/**
 * Diálogo para definir el objetivo personal de una prueba (F-02).
 *
 * El objetivo es una marca propia y opcional, distinta del mínimo para
 * aprobar. El campo acepta `mm:ss` o segundos en pruebas de tiempo y la
 * unidad base en el resto. Guardar solo se habilita con un valor válido.
 *
 * La jerarquía es la del resto de formularios: título con la prueba, una línea
 * de contexto, el campo con su unidad al final y las acciones apiladas.
 * Eliminar el objetivo queda como acción destructiva secundaria dentro del
 * cuerpo, separada de Guardar para no pulsarla por error.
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

    AppDialog(
        title = "Objetivo para $testName",
        subtitle = "Marca personal que quieres alcanzar. Es independiente del mínimo para aprobar.",
        icon = Icons.Outlined.Flag,
        onDismissRequest = { if (!isSaving) onDismiss() },
        dismissible = !isSaving,
        primaryAction = AppDialogAction(
            label = if (isSaving) "Guardando…" else "Guardar",
            onClick = { parsed?.let(onSave) },
            enabled = parsed != null,
            loading = isSaving
        ),
        secondaryAction = AppDialogAction(
            label = "Cancelar",
            onClick = onDismiss,
            enabled = !isSaving
        )
    ) {
        currentGoal?.let { goal ->
            Text(
                text = "Objetivo actual: ${formatStatValue(goal.targetValue, unit)}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        AppTextField(
            value = input,
            onValueChange = { text ->
                input = text
                if (error != null) onDismissError()
            },
            label = "Marca objetivo",
            supportingText = when {
                hasInput && parsed == null ->
                    "Introduce un valor mayor que cero. Ejemplo: ${goalExample(unit)}"
                isTime && parsed != null ->
                    "Se guardará como ${formatStatValue(parsed, unit)}"
                else -> "Ejemplo: ${goalExample(unit)}"
            },
            isError = hasInput && parsed == null,
            enabled = !isSaving,
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = if (isTime) KeyboardType.Text else KeyboardType.Decimal,
                imeAction = ImeAction.Done
            ),
            trailingContent = {
                Text(
                    text = goalUnitLabel(unit),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        )

        if (error != null) {
            FormError(text = error)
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
