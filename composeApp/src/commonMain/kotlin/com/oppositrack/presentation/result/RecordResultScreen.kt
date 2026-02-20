package com.oppositrack.presentation.result

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.oppositrack.domain.model.TestResultInput
import com.oppositrack.domain.model.TestUnit
import com.oppositrack.presentation.components.ModernCard
import com.oppositrack.presentation.theme.ButtonShape

/**
 * Screen to record a physical test result
 * Shows dynamic input fields based on test unit type
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordResultScreen(
    state: RecordResultState,
    onEvent: (RecordResultEvent) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Handle success navigation
    LaunchedEffect(state.success) {
        if (state.success) {
            onNavigateBack()
        }
    }

    // Show error snackbar
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(state.error) {
        state.error?.let { error ->
            snackbarHostState.showSnackbar(
                message = error,
                duration = SnackbarDuration.Short
            )
            onEvent(RecordResultEvent.ClearError)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Registrar Resultado") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver"
                        )
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            if (!state.isLoading) {
                FloatingActionButton(
                    onClick = { onEvent(RecordResultEvent.SaveResult) },
                    containerColor = MaterialTheme.colorScheme.primary,
                    shape = ButtonShape
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Guardar"
                    )
                }
            }
        }
    ) { paddingValues ->
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            when {
                state.isLoading -> {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
                else -> {
                    RecordResultContent(
                        state = state,
                        onEvent = onEvent
                    )
                }
            }
        }
    }
}

@Composable
private fun RecordResultContent(
    state: RecordResultState,
    onEvent: (RecordResultEvent) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Test info card
        ModernCard {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Prueba Física",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = state.testName,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Result input section
        ModernCard {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "Resultado",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )

                when (state.testUnit) {
                    TestUnit.TIME -> TimeInputFields(
                        timeResult = state.resultInput as? TestResultInput.TimeResult
                            ?: TestResultInput.TimeResult(),
                        onTimeChanged = { h, m, s, ms ->
                            onEvent(
                                RecordResultEvent.UpdateTimeResult(h, m, s, ms)
                            )
                        }
                    )
                    TestUnit.REPETITIONS -> RepetitionInputField(
                        repResult = state.resultInput as? TestResultInput.RepetitionResult
                            ?: TestResultInput.RepetitionResult(0),
                        onRepChanged = { count ->
                            onEvent(RecordResultEvent.UpdateRepetitionResult(count))
                        }
                    )
                    TestUnit.DISTANCE -> DistanceInputField(
                        distResult = state.resultInput as? TestResultInput.DistanceResult
                            ?: TestResultInput.DistanceResult(0.0),
                        onDistChanged = { meters ->
                            onEvent(RecordResultEvent.UpdateDistanceResult(meters))
                        }
                    )
                    TestUnit.POINTS -> PointsInputField(
                        pointsResult = state.resultInput as? TestResultInput.PointsResult
                            ?: TestResultInput.PointsResult(0.0),
                        onPointsChanged = { points ->
                            onEvent(RecordResultEvent.UpdatePointsResult(points))
                        }
                    )
                    TestUnit.CENTIMETERS -> CentimetersInputField(
                        cmResult = state.resultInput as? TestResultInput.CentimetersResult
                            ?: TestResultInput.CentimetersResult(0.0),
                        onCmChanged = { cm ->
                            onEvent(RecordResultEvent.UpdateCentimetersResult(cm))
                        }
                    )
                }
            }
        }

        // Pass/Fail switch
        ModernCard {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "¿Aprobado?",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Indica si superaste la marca mínima",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = state.passed,
                    onCheckedChange = { passed ->
                        onEvent(RecordResultEvent.UpdatePassed(passed))
                    }
                )
            }
        }

        // Notes input
        ModernCard {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Notas (opcional)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                OutlinedTextField(
                    value = state.notes,
                    onValueChange = { notes ->
                        onEvent(RecordResultEvent.UpdateNotes(notes))
                    },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Añade observaciones sobre el resultado...") },
                    minLines = 3,
                    maxLines = 5
                )
            }
        }

        // Spacer for FAB
        Spacer(modifier = Modifier.height(80.dp))
    }
}

@Composable
private fun TimeInputFields(
    timeResult: TestResultInput.TimeResult,
    onTimeChanged: (Int, Int, Int, Int) -> Unit
) {
    var hoursText by remember { mutableStateOf(timeResult.hours.toString()) }
    var minutesText by remember { mutableStateOf(timeResult.minutes.toString()) }
    var secondsText by remember { mutableStateOf(timeResult.seconds.toString()) }
    var millisecondsText by remember { mutableStateOf(timeResult.milliseconds.toString()) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = hoursText,
                onValueChange = { value ->
                    hoursText = value.filter { it.isDigit() }
                    onTimeChanged(
                        hoursText.toIntOrNull() ?: 0,
                        minutesText.toIntOrNull() ?: 0,
                        secondsText.toIntOrNull() ?: 0,
                        millisecondsText.toIntOrNull() ?: 0
                    )
                },
                modifier = Modifier.weight(1f),
                label = { Text("Horas") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true
            )
            OutlinedTextField(
                value = minutesText,
                onValueChange = { value ->
                    minutesText = value.filter { it.isDigit() }
                    onTimeChanged(
                        hoursText.toIntOrNull() ?: 0,
                        minutesText.toIntOrNull() ?: 0,
                        secondsText.toIntOrNull() ?: 0,
                        millisecondsText.toIntOrNull() ?: 0
                    )
                },
                modifier = Modifier.weight(1f),
                label = { Text("Minutos") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = secondsText,
                onValueChange = { value ->
                    secondsText = value.filter { it.isDigit() }
                    onTimeChanged(
                        hoursText.toIntOrNull() ?: 0,
                        minutesText.toIntOrNull() ?: 0,
                        secondsText.toIntOrNull() ?: 0,
                        millisecondsText.toIntOrNull() ?: 0
                    )
                },
                modifier = Modifier.weight(1f),
                label = { Text("Segundos") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true
            )
            OutlinedTextField(
                value = millisecondsText,
                onValueChange = { value ->
                    millisecondsText = value.filter { it.isDigit() }
                    onTimeChanged(
                        hoursText.toIntOrNull() ?: 0,
                        minutesText.toIntOrNull() ?: 0,
                        secondsText.toIntOrNull() ?: 0,
                        millisecondsText.toIntOrNull() ?: 0
                    )
                },
                modifier = Modifier.weight(1f),
                label = { Text("Milisegundos") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true
            )
        }
    }
}

@Composable
private fun RepetitionInputField(
    repResult: TestResultInput.RepetitionResult,
    onRepChanged: (Int) -> Unit
) {
    var countText by remember { mutableStateOf(repResult.count.toString()) }

    OutlinedTextField(
        value = countText,
        onValueChange = { value ->
            countText = value.filter { it.isDigit() }
            onRepChanged(countText.toIntOrNull() ?: 0)
        },
        modifier = Modifier.fillMaxWidth(),
        label = { Text("Número de repeticiones") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true
    )
}

@Composable
private fun DistanceInputField(
    distResult: TestResultInput.DistanceResult,
    onDistChanged: (Double) -> Unit
) {
    var metersText by remember { mutableStateOf(distResult.meters.toString()) }

    OutlinedTextField(
        value = metersText,
        onValueChange = { value ->
            // Allow digits and one decimal point
            val filtered = value.filter { it.isDigit() || it == '.' }
            if (filtered.count { it == '.' } <= 1) {
                metersText = filtered
                onDistChanged(metersText.toDoubleOrNull() ?: 0.0)
            }
        },
        modifier = Modifier.fillMaxWidth(),
        label = { Text("Distancia (metros)") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        suffix = { Text("m") }
    )
}

@Composable
private fun PointsInputField(
    pointsResult: TestResultInput.PointsResult,
    onPointsChanged: (Double) -> Unit
) {
    var pointsText by remember { mutableStateOf(pointsResult.points.toString()) }

    OutlinedTextField(
        value = pointsText,
        onValueChange = { value ->
            // Allow digits and one decimal point
            val filtered = value.filter { it.isDigit() || it == '.' }
            if (filtered.count { it == '.' } <= 1) {
                pointsText = filtered
                onPointsChanged(pointsText.toDoubleOrNull() ?: 0.0)
            }
        },
        modifier = Modifier.fillMaxWidth(),
        label = { Text("Puntos") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        suffix = { Text("pts") }
    )
}

@Composable
private fun CentimetersInputField(
    cmResult: TestResultInput.CentimetersResult,
    onCmChanged: (Double) -> Unit
) {
    var cmText by remember { mutableStateOf(cmResult.centimeters.toString()) }

    OutlinedTextField(
        value = cmText,
        onValueChange = { value ->
            // Allow digits and one decimal point
            val filtered = value.filter { it.isDigit() || it == '.' }
            if (filtered.count { it == '.' } <= 1) {
                cmText = filtered
                onCmChanged(cmText.toDoubleOrNull() ?: 0.0)
            }
        },
        modifier = Modifier.fillMaxWidth(),
        label = { Text("Altura/Distancia (centímetros)") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        suffix = { Text("cm") }
    )
}
