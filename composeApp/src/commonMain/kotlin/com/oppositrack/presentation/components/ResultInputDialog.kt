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
import com.oppositrack.domain.model.Gender
import com.oppositrack.domain.model.PassingCriteria
import com.oppositrack.domain.model.PhysicalTest
import com.oppositrack.domain.model.TestResultInput
import com.oppositrack.domain.model.TestUnit
import com.oppositrack.domain.model.formatResult
import com.oppositrack.domain.model.passes

/**
 * Dialog for inputting test results
 * Shows different input UIs based on the measurement unit
 *
 * @param testName Name of the physical test
 * @param testUnit Measurement unit for the test
 * @param physicalTest Optional physical test with gender-specific criteria
 * @param userGender User's gender for selecting appropriate passing criteria
 * @param passingCriteria Deprecated: Use physicalTest + userGender instead
 * @param onDismiss Callback when dialog is dismissed
 * @param onConfirm Callback when result is confirmed
 */
@Composable
fun ResultInputDialog(
    testName: String,
    testUnit: TestUnit,
    physicalTest: PhysicalTest? = null,
    userGender: Gender? = null,
    passingCriteria: PassingCriteria? = null,
    onDismiss: () -> Unit,
    onConfirm: (TestResultInput, String?) -> Unit
) {
    // Select appropriate passing criteria based on gender
    val effectiveCriteria = when {
        physicalTest != null && userGender != null -> {
            when (userGender) {
                Gender.MALE -> physicalTest.passingCriteriaMale
                Gender.FEMALE -> physicalTest.passingCriteriaFemale
            }
        }
        else -> passingCriteria
    }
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
                if (effectiveCriteria != null) {
                    val passed = resultInput.passes(effectiveCriteria)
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
    var textValue by remember(value) { mutableStateOf(value.toString()) }

    OutlinedTextField(
        value = textValue,
        onValueChange = { newValue ->
            // Allow empty string or valid numbers only
            if (newValue.isEmpty() || newValue.all { it.isDigit() }) {
                textValue = newValue
                // Convert to Int, treating empty as 0
                val intValue = newValue.toIntOrNull() ?: 0
                onValueChange(intValue)
            }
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
    var textValue by remember(repetitionResult.count) {
        mutableStateOf(repetitionResult.count.toString())
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Número de Repeticiones",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )

        OutlinedTextField(
            value = textValue,
            onValueChange = { newValue ->
                // Allow empty string or valid numbers only
                if (newValue.isEmpty() || newValue.all { it.isDigit() }) {
                    textValue = newValue
                    // Convert to Int, treating empty as 0
                    val intValue = newValue.toIntOrNull() ?: 0
                    onRepetitionsChange(TestResultInput.RepetitionResult(intValue))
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
    var textValue by remember(distanceResult.meters) {
        mutableStateOf(if (distanceResult.meters == 0.0) "" else distanceResult.meters.toString())
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Distancia",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )

        OutlinedTextField(
            value = textValue,
            onValueChange = { newValue ->
                // Allow empty, digits, and one decimal point
                if (newValue.isEmpty() || newValue.matches(Regex("^\\d*\\.?\\d*$"))) {
                    textValue = newValue
                    // Convert to Double, treating empty as 0.0
                    val doubleValue = newValue.toDoubleOrNull() ?: 0.0
                    onDistanceChange(TestResultInput.DistanceResult(doubleValue))
                }
            },
            label = { Text("Metros") },
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            suffix = { Text("m") },
            placeholder = { Text("0.0") }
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
    var textValue by remember(pointsResult.points) {
        mutableStateOf(if (pointsResult.points == 0.0) "" else pointsResult.points.toString())
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Puntuación",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )

        OutlinedTextField(
            value = textValue,
            onValueChange = { newValue ->
                // Allow empty, digits, and one decimal point
                if (newValue.isEmpty() || newValue.matches(Regex("^\\d*\\.?\\d*$"))) {
                    textValue = newValue
                    // Convert to Double, treating empty as 0.0
                    val doubleValue = newValue.toDoubleOrNull() ?: 0.0
                    onPointsChange(TestResultInput.PointsResult(doubleValue))
                }
            },
            label = { Text("Puntos") },
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            placeholder = { Text("0.0") }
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
    var textValue by remember(centimetersResult.centimeters) {
        mutableStateOf(if (centimetersResult.centimeters == 0.0) "" else centimetersResult.centimeters.toString())
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Altura/Distancia",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )

        OutlinedTextField(
            value = textValue,
            onValueChange = { newValue ->
                // Allow empty, digits, and one decimal point
                if (newValue.isEmpty() || newValue.matches(Regex("^\\d*\\.?\\d*$"))) {
                    textValue = newValue
                    // Convert to Double, treating empty as 0.0
                    val doubleValue = newValue.toDoubleOrNull() ?: 0.0
                    onCentimetersChange(TestResultInput.CentimetersResult(doubleValue))
                }
            },
            label = { Text("Centímetros") },
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            suffix = { Text("cm") },
            placeholder = { Text("0.0") }
        )
    }
}
