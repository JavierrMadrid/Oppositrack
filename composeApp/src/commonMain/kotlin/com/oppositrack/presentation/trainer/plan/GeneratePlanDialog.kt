package com.oppositrack.presentation.trainer.plan

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oppositrack.domain.model.TrainingPlan
import com.oppositrack.presentation.theme.ButtonShape
import com.oppositrack.presentation.theme.Sizes
import com.oppositrack.presentation.theme.Spacing
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toLocalDateTime
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * P-09 · diálogo para generar un borrador de plan inverso desde la fecha de
 * examen.
 *
 * El examen se precarga con el del perfil del cliente. La duración es
 * automática por defecto y se puede fijar entre 4 y 24 semanas. Antes de
 * generar se muestra un resumen con fechas, duración y sesiones, para que el
 * entrenador confirme sin abrir el plan.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GeneratePlanDialog(
    clientId: String,
    initialExamDate: String?,
    onDismiss: () -> Unit,
    onGenerated: (TrainingPlan) -> Unit,
    // Cada apertura usa un ViewModel nuevo: al cancelar y volver a abrir no se
    // reutiliza el formulario ni el plan generado de la vez anterior.
    sessionKey: Int = 0,
    viewModel: GeneratePlanViewModel = koinViewModel(
        key = "generate-plan-$sessionKey"
    ) {
        parametersOf(clientId, initialExamDate)
    }
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(state.generatedPlan) {
        state.generatedPlan?.let(onGenerated)
    }

    if (state.showExamDatePicker) {
        PlanDatePickerDialog(
            title = "Fecha de examen",
            initialDate = state.examDate,
            onDateSelected = { viewModel.onEvent(GeneratePlanEvent.SelectExamDate(it)) },
            onDismiss = { viewModel.onEvent(GeneratePlanEvent.CloseExamDatePicker) }
        )
    }

    if (state.showStartDatePicker) {
        PlanDatePickerDialog(
            title = "Inicio del plan",
            initialDate = state.startDate,
            onDateSelected = { viewModel.onEvent(GeneratePlanEvent.SelectStartDate(it)) },
            onDismiss = { viewModel.onEvent(GeneratePlanEvent.CloseStartDatePicker) }
        )
    }

    AlertDialog(
        onDismissRequest = { if (!state.isGenerating) onDismiss() },
        title = { Text("Generar plan de entrenamiento") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Spacing.lg)
            ) {
                Text(
                    text = "Prepara un plan inverso hacia el examen. Podrás ajustar " +
                        "cada semana, sus bloques y sus plantillas.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                PlanDateButton(
                    label = "Fecha de examen",
                    value = state.examDate,
                    placeholder = "Elegir fecha (obligatoria)",
                    enabled = !state.isGenerating,
                    onClick = { viewModel.onEvent(GeneratePlanEvent.OpenExamDatePicker) }
                )

                PlanDateButton(
                    label = "Inicio del plan",
                    value = state.startDate,
                    placeholder = "Elegir lunes de inicio",
                    enabled = !state.isGenerating,
                    onClick = { viewModel.onEvent(GeneratePlanEvent.OpenStartDatePicker) }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Duración automática",
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Text(
                            text = if (state.autoWeeks) {
                                "Calculada desde la fecha de examen (4–24 semanas)"
                            } else {
                                "Puedes cambiarla con los botones"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = state.autoWeeks,
                        onCheckedChange = {
                            viewModel.onEvent(GeneratePlanEvent.SetAutoWeeks(it))
                        },
                        enabled = !state.isGenerating
                    )
                }

                if (!state.autoWeeks) {
                    StepperRow(
                        label = "Duración",
                        value = state.totalWeeks,
                        valueLabel = "${state.totalWeeks} semanas",
                        min = GeneratePlanViewModel.MIN_WEEKS,
                        max = GeneratePlanViewModel.MAX_WEEKS,
                        enabled = !state.isGenerating,
                        onDecrease = {
                            viewModel.onEvent(GeneratePlanEvent.ChangeWeeks(state.totalWeeks - 1))
                        },
                        onIncrease = {
                            viewModel.onEvent(GeneratePlanEvent.ChangeWeeks(state.totalWeeks + 1))
                        }
                    )
                }

                StepperRow(
                    label = "Sesiones por semana",
                    value = state.sessionsPerWeek,
                    valueLabel = state.sessionsPerWeek.toString(),
                    min = GeneratePlanViewModel.MIN_SESSIONS_PER_WEEK,
                    max = GeneratePlanViewModel.MAX_SESSIONS_PER_WEEK,
                    enabled = !state.isGenerating,
                    onDecrease = {
                        viewModel.onEvent(
                            GeneratePlanEvent.ChangeSessionsPerWeek(state.sessionsPerWeek - 1)
                        )
                    },
                    onIncrease = {
                        viewModel.onEvent(
                            GeneratePlanEvent.ChangeSessionsPerWeek(state.sessionsPerWeek + 1)
                        )
                    }
                )

                PlanSummaryCard(state = state)

                state.error?.let { error ->
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { viewModel.onEvent(GeneratePlanEvent.Submit) },
                enabled = state.canSubmit,
                shape = ButtonShape
            ) {
                if (state.isGenerating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(Sizes.iconSmall),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(Spacing.sm))
                    Text("Generando…")
                } else {
                    Text("Generar plan")
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !state.isGenerating
            ) {
                Text("Cancelar")
            }
        }
    )
}

/**
 * Botón de fecha de solo lectura. El texto visible y la descripción accesible
 * incluyen la etiqueta y la fecha elegida, sin depender del icono.
 */
@Composable
private fun PlanDateButton(
    label: String,
    value: LocalDate?,
    placeholder: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val valueText = value?.let(::formatPlanDate) ?: placeholder
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = Sizes.touchTarget),
        shape = ButtonShape
    ) {
        Icon(
            imageVector = Icons.Default.CalendarMonth,
            contentDescription = null,
            modifier = Modifier.size(Sizes.iconMedium)
        )
        Spacer(modifier = Modifier.width(Spacing.sm))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun StepperRow(
    label: String,
    value: Int,
    valueLabel: String,
    min: Int,
    max: Int,
    enabled: Boolean,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f)
        )
        IconButton(
            onClick = onDecrease,
            enabled = enabled && value > min,
            modifier = Modifier.size(Sizes.touchTarget)
        ) {
            Icon(
                imageVector = Icons.Default.Remove,
                contentDescription = "Reducir $label"
            )
        }
        Text(
            text = valueLabel,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .semantics { contentDescription = "$label: $valueLabel" }
                .padding(horizontal = Spacing.sm)
        )
        IconButton(
            onClick = onIncrease,
            enabled = enabled && value < max,
            modifier = Modifier.size(Sizes.touchTarget)
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = "Aumentar $label"
            )
        }
    }
}

/**
 * Resumen previo a generar. Si falta el examen, invita a elegirlo en lugar de
 * enseñar una duración inventada.
 */
@Composable
private fun PlanSummaryCard(state: GeneratePlanState) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs)
        ) {
            Text(
                text = "Resumen del plan",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )

            if (!state.hasValidRange) {
                Text(
                    text = "Elige una fecha de examen posterior al inicio para ver " +
                        "la duración y el final del plan.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                return@Column
            }

            Text(
                text = "Del ${formatPlanDate(state.startDate)} al " +
                    "${state.endDate?.let(::formatPlanDate).orEmpty()}",
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                text = "${state.effectiveWeeks} semanas · " +
                    "${state.sessionsPerWeek} sesiones por semana",
                style = MaterialTheme.typography.bodyMedium
            )
            state.examDate?.let { exam ->
                Text(
                    text = "Examen: ${formatPlanDate(exam)}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Text(
                text = "Empezará como borrador, solo visible para ti.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * DatePicker de Material 3. La conversión usa UTC en ambos sentidos para no
 * desplazar un día en husos con offset negativo, igual que en el resto de la app.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlanDatePickerDialog(
    title: String,
    initialDate: LocalDate?,
    onDateSelected: (LocalDate) -> Unit,
    onDismiss: () -> Unit
) {
    val today = remember {
        Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date
    }
    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = (initialDate ?: today)
            .atStartOfDayIn(TimeZone.UTC)
            .toEpochMilliseconds()
    )

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    datePickerState.selectedDateMillis?.let { millis ->
                        val date = Instant.fromEpochMilliseconds(millis)
                            .toLocalDateTime(TimeZone.UTC)
                            .date
                        onDateSelected(date)
                    }
                },
                enabled = datePickerState.selectedDateMillis != null
            ) {
                Text("Aceptar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    ) {
        DatePicker(
            state = datePickerState,
            title = {
                Text(
                    text = title,
                    modifier = Modifier.padding(start = Spacing.xxl, top = Spacing.lg)
                )
            }
        )
    }
}
