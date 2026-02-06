package com.oppositrack.presentation.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.oppositrack.domain.model.PassingCriteria
import com.oppositrack.domain.model.TestResultInput
import com.oppositrack.domain.model.TestUnit
import com.oppositrack.domain.model.formatResult
import com.oppositrack.domain.model.passes

/**
 * Dialog for inputting test results
 * Shows different input UIs based on the measurement unit
 */
@Composable
fun ResultInputDialog(
    testName: String,
    testUnit: TestUnit,
    passingCriteria: PassingCriteria?,
    onDismiss: () -> Unit,
    onConfirm: (TestResultInput, String?) -> Unit
) {
    var resultInput by remember {
        mutableStateOf<TestResultInput>(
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

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Resultado de la Prueba",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Test name
                Text(
                    text = testName,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium
                )

                HorizontalDivider()

                // Input based on test unit
                when (testUnit) {
                    TestUnit.TIME -> TimeInputSection(
                        timeResult = resultInput as TestResultInput.TimeResult,
                        onTimeChange = { resultInput = it }
                    )
                    TestUnit.REPETITIONS -> RepetitionsInputSection(
                        repetitionResult = resultInput as TestResultInput.RepetitionResult,
                        onRepetitionsChange = { resultInput = it }
                    )
                    TestUnit.DISTANCE -> DistanceInputSection(
                        distanceResult = resultInput as TestResultInput.DistanceResult,
                        onDistanceChange = { resultInput = it }
                    )
                    TestUnit.POINTS -> PointsInputSection(
                        pointsResult = resultInput as TestResultInput.PointsResult,
                        onPointsChange = { resultInput = it }
                    )
                    TestUnit.CENTIMETERS -> CentimetersInputSection(
                        centimetersResult = resultInput as TestResultInput.CentimetersResult,
                        onCentimetersChange = { resultInput = it }
                    )
                }

                // Passing indicator
                if (passingCriteria != null) {
                    val passed = resultInput.passes(passingCriteria)
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (passed) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.errorContainer
                            }
                        )
                    ) {
                        Text(
                            text = if (passed) "✓ Aprobado" else "✗ No Aprobado",
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = if (passed) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onErrorContainer
                            }
                        )
                    }
                }

                // Notes input
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notas (opcional)") },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 3,
                    placeholder = { Text("Añade cualquier observación...") }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(resultInput, notes.ifBlank { null }) }
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

/**
 * Time input section (hours, minutes, seconds)
 */
@Composable
private fun TimeInputSection(
    timeResult: TestResultInput.TimeResult,
    onTimeChange: (TestResultInput.TimeResult) -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Tiempo",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Hours
            TimeFieldInput(
                value = timeResult.hours,
                label = "Horas",
                onValueChange = { onTimeChange(timeResult.copy(hours = it)) },
                modifier = Modifier.weight(1f)
            )

            // Minutes
            TimeFieldInput(
                value = timeResult.minutes,
                label = "Min",
                onValueChange = { onTimeChange(timeResult.copy(minutes = it)) },
                modifier = Modifier.weight(1f)
            )

            // Seconds
            TimeFieldInput(
                value = timeResult.seconds,
                label = "Seg",
                onValueChange = { onTimeChange(timeResult.copy(seconds = it)) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun TimeFieldInput(
    value: Int,
    label: String,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value.toString(),
        onValueChange = { newValue ->
            newValue.toIntOrNull()?.let { onValueChange(it) }
        },
        label = { Text(label) },
        modifier = modifier,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true
    )
}

/**
 * Repetitions input section
 */
@Composable
private fun RepetitionsInputSection(
    repetitionResult: TestResultInput.RepetitionResult,
    onRepetitionsChange: (TestResultInput.RepetitionResult) -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Número de Repeticiones",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )

        OutlinedTextField(
            value = repetitionResult.count.toString(),
            onValueChange = { newValue ->
                newValue.toIntOrNull()?.let {
                    onRepetitionsChange(TestResultInput.RepetitionResult(it))
                }
            },
            label = { Text("Repeticiones") },
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true
        )
    }
}

/**
 * Distance input section (meters)
 */
@Composable
private fun DistanceInputSection(
    distanceResult: TestResultInput.DistanceResult,
    onDistanceChange: (TestResultInput.DistanceResult) -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Distancia",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )

        OutlinedTextField(
            value = distanceResult.meters.toString(),
            onValueChange = { newValue ->
                newValue.toDoubleOrNull()?.let {
                    onDistanceChange(TestResultInput.DistanceResult(it))
                }
            },
            label = { Text("Metros") },
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            suffix = { Text("m") }
        )
    }
}

/**
 * Points input section
 */
@Composable
private fun PointsInputSection(
    pointsResult: TestResultInput.PointsResult,
    onPointsChange: (TestResultInput.PointsResult) -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Puntuación",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )

        OutlinedTextField(
            value = pointsResult.points.toString(),
            onValueChange = { newValue ->
                newValue.toDoubleOrNull()?.let {
                    onPointsChange(TestResultInput.PointsResult(it))
                }
            },
            label = { Text("Puntos") },
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true
        )
    }
}

/**
 * Centimeters input section
 */
@Composable
private fun CentimetersInputSection(
    centimetersResult: TestResultInput.CentimetersResult,
    onCentimetersChange: (TestResultInput.CentimetersResult) -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Altura/Distancia",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )

        OutlinedTextField(
            value = centimetersResult.centimeters.toString(),
            onValueChange = { newValue ->
                newValue.toDoubleOrNull()?.let {
                    onCentimetersChange(TestResultInput.CentimetersResult(it))
                }
            },
            label = { Text("Centímetros") },
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            suffix = { Text("cm") }
        )
    }
}
