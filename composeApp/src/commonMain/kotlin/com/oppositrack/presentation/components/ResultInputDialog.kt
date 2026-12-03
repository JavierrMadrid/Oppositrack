package com.oppositrack.presentation.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.oppositrack.domain.model.Gender
import com.oppositrack.domain.model.PassingCriteria
import com.oppositrack.domain.model.PhysicalTest
import com.oppositrack.domain.model.TestResultInput
import com.oppositrack.domain.model.TestUnit
import com.oppositrack.core.util.formatDecimals
import com.oppositrack.domain.model.getPassingCriteria
import com.oppositrack.domain.model.passes
import com.oppositrack.presentation.theme.ButtonShape
import com.oppositrack.presentation.theme.CardShape
import com.oppositrack.presentation.theme.Sizes
import com.oppositrack.presentation.theme.Spacing

/**
 * Dialog for inputting a test result.
 *
 * Replaces the stock AlertDialog with a calm, focused sheet: one large value
 * input, a discreet passing indicator and a single primary action.
 */
@Composable
fun ResultInputDialog(
    testName: String,
    testUnit: TestUnit,
    physicalTest: PhysicalTest? = null,
    userGender: Gender? = null,
    userAge: Int? = null,
    passingCriteria: PassingCriteria? = null,
    onDismiss: () -> Unit,
    onConfirm: (TestResultInput, String?) -> Unit
) {
    val effectiveCriteria = when {
        physicalTest != null && userGender != null ->
            physicalTest.getPassingCriteria(userGender, userAge)
        else -> passingCriteria
    }

    var resultInput by remember {
        mutableStateOf(
            when (testUnit) {
                TestUnit.TIME -> TestResultInput.TimeResult()
                TestUnit.REPETITIONS -> TestResultInput.RepetitionResult(0)
                TestUnit.DISTANCE -> TestResultInput.DistanceResult(0.0)
                TestUnit.POINTS -> TestResultInput.PointsResult(0.0)
                TestUnit.CENTIMETERS -> TestResultInput.CentimetersResult(0.0)
            }
        )
    }
    var notes by remember { mutableStateOf("") }

    val hasValue = when (val input = resultInput) {
        is TestResultInput.TimeResult -> input.rawValue > 0.0
        is TestResultInput.RepetitionResult -> input.count > 0
        is TestResultInput.DistanceResult -> input.meters > 0.0
        is TestResultInput.PointsResult -> input.points > 0.0
        is TestResultInput.CentimetersResult -> input.centimeters > 0.0
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = ResultDialogDefaults.maxWidth)
                .padding(vertical = Spacing.xl)
                .imePadding(),
            shape = CardShape,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(ResultDialogDefaults.borderWidth, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(Spacing.xl),
                verticalArrangement = Arrangement.spacedBy(Spacing.xl)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(Spacing.xs)
                    ) {
                        Text(
                            text = "REGISTRAR RESULTADO",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = testName,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Cerrar",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                when (testUnit) {
                    TestUnit.TIME -> TimeInputSection(
                        timeResult = resultInput as TestResultInput.TimeResult,
                        onTimeChange = { resultInput = it }
                    )
                    TestUnit.REPETITIONS -> RepetitionsInputSection(
                        repetitionResult = resultInput as TestResultInput.RepetitionResult,
                        onRepetitionsChange = { resultInput = it }
                    )
                    TestUnit.DISTANCE -> DecimalInputSection(
                        title = "Distancia",
                        value = (resultInput as TestResultInput.DistanceResult).meters,
                        unitLabel = "m",
                        onValueChange = { resultInput = TestResultInput.DistanceResult(it) }
                    )
                    TestUnit.POINTS -> DecimalInputSection(
                        title = "Puntuación",
                        value = (resultInput as TestResultInput.PointsResult).points,
                        unitLabel = "pts",
                        onValueChange = { resultInput = TestResultInput.PointsResult(it) }
                    )
                    TestUnit.CENTIMETERS -> DecimalInputSection(
                        title = "Altura / distancia",
                        value = (resultInput as TestResultInput.CentimetersResult).centimeters,
                        unitLabel = "cm",
                        onValueChange = { resultInput = TestResultInput.CentimetersResult(it) }
                    )
                }

                if (effectiveCriteria != null) {
                    ResultStatus(
                        hasValue = hasValue,
                        passed = hasValue && resultInput.passes(effectiveCriteria),
                        criteriaText = criteriaDescription(effectiveCriteria, testUnit)
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    Text(
                        text = "Notas (opcional)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        maxLines = 3,
                        placeholder = { Text("Añade una observación") },
                        shape = MaterialTheme.shapes.medium,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                        )
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    Button(
                        onClick = { onConfirm(resultInput, notes.ifBlank { null }) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = Sizes.buttonMinHeight),
                        shape = ButtonShape
                    ) {
                        Text(
                            text = "Guardar resultado",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Cancelar")
                    }
                }
            }
        }
    }
}

@Composable
private fun ResultStatus(
    hasValue: Boolean,
    passed: Boolean,
    criteriaText: String?
) {
    val container = when {
        !hasValue -> MaterialTheme.colorScheme.surfaceVariant
        passed -> MaterialTheme.colorScheme.tertiaryContainer
        else -> MaterialTheme.colorScheme.errorContainer
    }
    val content = when {
        !hasValue -> MaterialTheme.colorScheme.onSurfaceVariant
        passed -> MaterialTheme.colorScheme.onTertiaryContainer
        else -> MaterialTheme.colorScheme.onErrorContainer
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = container
    ) {
        Row(
            modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.md),
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = when {
                    !hasValue -> Icons.Default.WarningAmber
                    passed -> Icons.Default.CheckCircle
                    else -> Icons.Default.Close
                },
                contentDescription = null,
                modifier = Modifier.size(Sizes.iconMedium),
                tint = content
            )
            Column {
                Text(
                    text = when {
                        !hasValue -> "Introduce un resultado"
                        passed -> "Apto"
                        else -> "No apto"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = content
                )
                criteriaText?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = content.copy(alpha = 0.8f)
                    )
                }
            }
        }
    }
}

@Composable
private fun RepetitionsInputSection(
    repetitionResult: TestResultInput.RepetitionResult,
    onRepetitionsChange: (TestResultInput.RepetitionResult) -> Unit
) {
    var textValue by remember {
        mutableStateOf(repetitionResult.count.toString())
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.md)
    ) {
        Text(
            text = "¿Cuántas repeticiones?",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilledTonalIconButton(
                onClick = {
                    val next = (repetitionResult.count - 1).coerceAtLeast(0)
                    textValue = next.toString()
                    onRepetitionsChange(TestResultInput.RepetitionResult(next))
                },
                enabled = repetitionResult.count > 0,
                modifier = Modifier.size(ResultDialogDefaults.stepSize)
            ) {
                Icon(Icons.Default.Remove, contentDescription = "Quitar una repetición")
            }

            NumericField(
                value = textValue,
                onValueChange = { newValue ->
                    if (newValue.isEmpty() || newValue.all { it.isDigit() }) {
                        textValue = newValue
                        onRepetitionsChange(
                            TestResultInput.RepetitionResult(newValue.toIntOrNull() ?: 0)
                        )
                    }
                },
                unit = "reps",
                modifier = Modifier.width(ResultDialogDefaults.numberFieldWidth)
            )

            FilledTonalIconButton(
                onClick = {
                    val next = repetitionResult.count + 1
                    textValue = next.toString()
                    onRepetitionsChange(TestResultInput.RepetitionResult(next))
                },
                modifier = Modifier.size(ResultDialogDefaults.stepSize)
            ) {
                Icon(Icons.Default.Add, contentDescription = "Añadir una repetición")
            }
        }
    }
}

@Composable
private fun TimeInputSection(
    timeResult: TestResultInput.TimeResult,
    onTimeChange: (TestResultInput.TimeResult) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm)
    ) {
        Text(
            text = "Tiempo",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
        ) {
            TimeField(
                value = timeResult.hours,
                label = "Horas",
                onValueChange = { onTimeChange(timeResult.copy(hours = it)) },
                modifier = Modifier.weight(1f)
            )
            TimeField(
                value = timeResult.minutes,
                label = "Min",
                onValueChange = { onTimeChange(timeResult.copy(minutes = it)) },
                modifier = Modifier.weight(1f)
            )
            TimeField(
                value = timeResult.seconds,
                label = "Seg",
                onValueChange = { onTimeChange(timeResult.copy(seconds = it)) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun TimeField(
    value: Int,
    label: String,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var textValue by remember { mutableStateOf(value.toString()) }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(Spacing.xs)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedTextField(
            value = textValue,
            onValueChange = { newValue ->
                if (newValue.isEmpty() || newValue.all { it.isDigit() }) {
                    textValue = newValue
                    onValueChange(newValue.toIntOrNull() ?: 0)
                }
            },
            modifier = Modifier.fillMaxWidth(),
            textStyle = MaterialTheme.typography.titleLarge.copy(textAlign = TextAlign.Center),
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            shape = MaterialTheme.shapes.medium,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
            )
        )
    }
}

@Composable
private fun DecimalInputSection(
    title: String,
    value: Double,
    unitLabel: String,
    onValueChange: (Double) -> Unit
) {
    var textValue by remember {
        mutableStateOf(if (value == 0.0) "" else value.toString())
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        NumericField(
            value = textValue,
            onValueChange = { newValue ->
                if (newValue.isEmpty() || newValue.matches(Regex("^\\d*[.,]?\\d*$"))) {
                    textValue = newValue
                    onValueChange(newValue.replace(',', '.').toDoubleOrNull() ?: 0.0)
                }
            },
            unit = unitLabel,
            keyboardType = KeyboardType.Decimal,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun NumericField(
    value: String,
    onValueChange: (String) -> Unit,
    unit: String,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Number
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        textStyle = MaterialTheme.typography.headlineSmall.copy(textAlign = TextAlign.Center),
        singleLine = true,
        suffix = {
            Text(
                text = unit,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        shape = MaterialTheme.shapes.medium,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
        )
    )
}

private object ResultDialogDefaults {
    val maxWidth = 440.dp
    val numberFieldWidth = 150.dp
    val stepSize = 48.dp
    val borderWidth = 1.dp
}

private fun criteriaDescription(criteria: PassingCriteria, unit: TestUnit): String? {
    fun format(value: Double): String = when (unit) {
        TestUnit.TIME -> if (value >= 60.0) {
            val minutes = (value / 60).toInt()
            val seconds = value - minutes * 60
            minutes.toString() + "m " + seconds.formatDecimals(1) + "s"
        } else {
            value.formatDecimals(1) + " s"
        }
        TestUnit.REPETITIONS -> value.toInt().toString() + " repeticiones"
        TestUnit.DISTANCE -> value.formatDecimals(2) + " m"
        TestUnit.POINTS -> value.formatDecimals(1) + " puntos"
        TestUnit.CENTIMETERS -> value.formatDecimals(0) + " cm"
    }

    return when {
        criteria.targetValue != null -> "Objetivo: " + format(criteria.targetValue)
        criteria.minValue != null && criteria.maxValue != null ->
            "Entre " + format(criteria.minValue) + " y " + format(criteria.maxValue)
        criteria.minValue != null -> "Mínimo " + format(criteria.minValue)
        criteria.maxValue != null -> "Máximo " + format(criteria.maxValue)
        else -> null
    }
}
