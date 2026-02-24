package com.oppositrack.presentation.trainer.training

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.oppositrack.domain.model.TrainerGroup
import com.oppositrack.domain.model.User
import com.oppositrack.presentation.theme.ButtonShape
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month

/**
 * Full-screen form for creating a training assignment from the trainer calendar.
 *
 * Replaces the old [AlertDialog] in CalendarScreen.
 *
 * Allows the trainer to:
 *  1. Select assignment target: individual client or group
 *  2. Select creation mode: template, blank, test simulation
 *  3. Confirm → navigation to the appropriate next screen
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateTrainerTrainingScreen(
    selectedDate: LocalDate,
    clients: List<User>,
    groups: List<TrainerGroup>,
    onNavigateBack: () -> Unit,
    onTemplateSelected: (clientId: String) -> Unit,
    onGroupTemplateSelected: (groupId: String) -> Unit,
    onBlankSelected: (clientId: String) -> Unit,
    onGroupBlankSelected: (groupId: String) -> Unit,
    onTestSimulationSelected: (clientId: String) -> Unit,
    onGroupTestSimulationSelected: (groupId: String) -> Unit
) {
    var assignmentType by remember { mutableStateOf<String?>(null) }   // "CLIENT" or "GROUP"
    var selectedClient by remember { mutableStateOf<User?>(null) }
    var selectedGroup by remember { mutableStateOf<TrainerGroup?>(null) }
    var selectedCreationMode by remember { mutableStateOf<String?>(null) } // "TEMPLATE", "BLANK", "TEST_SIMULATION"
    var expandedClient by remember { mutableStateOf(false) }
    var expandedGroup by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Añadir Entrenamiento",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = formatDateLong(selectedDate),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver"
                        )
                    }
                }
            )
        },
        bottomBar = {
            val hasValidSelection = when (assignmentType) {
                "CLIENT" -> selectedClient != null
                "GROUP" -> selectedGroup != null
                else -> false
            }
            val canConfirm = hasValidSelection && selectedCreationMode != null

            Surface(
                tonalElevation = 3.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = {
                        when (assignmentType) {
                            "CLIENT" -> selectedClient?.let { client ->
                                when (selectedCreationMode) {
                                    "TEMPLATE" -> onTemplateSelected(client.id)
                                    "TEST_SIMULATION" -> onTestSimulationSelected(client.id)
                                    else -> onBlankSelected(client.id)
                                }
                            }
                            "GROUP" -> selectedGroup?.let { group ->
                                when (selectedCreationMode) {
                                    "TEMPLATE" -> onGroupTemplateSelected(group.id)
                                    "TEST_SIMULATION" -> onGroupTestSimulationSelected(group.id)
                                    else -> onGroupBlankSelected(group.id)
                                }
                            }
                        }
                    },
                    enabled = canConfirm,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                        .navigationBarsPadding(),
                    shape = ButtonShape
                ) {
                    Text("Continuar")
                }
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            // ── Section: assignment target ─────────────────────────────────
            SectionLabel(text = "Asignar a")

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SelectableButton(
                    text = "Cliente",
                    selected = assignmentType == "CLIENT",
                    onClick = {
                        assignmentType = "CLIENT"
                        selectedGroup = null
                    },
                    modifier = Modifier.weight(1f)
                )
                SelectableButton(
                    text = "Grupo",
                    selected = assignmentType == "GROUP",
                    onClick = {
                        assignmentType = "GROUP"
                        selectedClient = null
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            // ── Client selector ────────────────────────────────────────────
            if (assignmentType == "CLIENT") {
                ExposedDropdownMenuBox(
                    expanded = expandedClient,
                    onExpandedChange = { expandedClient = it }
                ) {
                    OutlinedTextField(
                        value = selectedClient?.name ?: "",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Cliente") },
                        placeholder = { Text("Selecciona un cliente") },
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedClient)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable, true)
                    )
                    ExposedDropdownMenu(
                        expanded = expandedClient,
                        onDismissRequest = { expandedClient = false }
                    ) {
                        clients.forEach { client ->
                            DropdownMenuItem(
                                text = { Text(client.name) },
                                onClick = {
                                    selectedClient = client
                                    expandedClient = false
                                }
                            )
                        }
                    }
                }
            }

            // ── Group selector ─────────────────────────────────────────────
            if (assignmentType == "GROUP") {
                ExposedDropdownMenuBox(
                    expanded = expandedGroup,
                    onExpandedChange = { expandedGroup = it }
                ) {
                    OutlinedTextField(
                        value = selectedGroup?.name ?: "",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Grupo") },
                        placeholder = { Text("Selecciona un grupo") },
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedGroup)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable, true)
                    )
                    ExposedDropdownMenu(
                        expanded = expandedGroup,
                        onDismissRequest = { expandedGroup = false }
                    ) {
                        groups.forEach { group ->
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(
                                            text = group.name,
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.Medium
                                        )
                                        group.description?.takeIf { it.isNotBlank() }?.let { desc ->
                                            Text(
                                                text = desc,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                },
                                onClick = {
                                    selectedGroup = group
                                    expandedGroup = false
                                }
                            )
                        }
                    }
                }

                // Info chip for groups
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Info,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = "El entrenamiento se asignará a todos los miembros del grupo",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }

            // ── Section: creation mode ─────────────────────────────────────
            SectionLabel(text = "Modo de creación")

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SelectableButton(
                    text = "Desde plantilla",
                    selected = selectedCreationMode == "TEMPLATE",
                    onClick = { selectedCreationMode = "TEMPLATE" },
                    modifier = Modifier.fillMaxWidth()
                )
                SelectableButton(
                    text = "Desde cero",
                    selected = selectedCreationMode == "BLANK",
                    onClick = { selectedCreationMode = "BLANK" },
                    modifier = Modifier.fillMaxWidth()
                )
                SelectableButton(
                    text = "Simulación de prueba",
                    selected = selectedCreationMode == "TEST_SIMULATION",
                    onClick = { selectedCreationMode = "TEST_SIMULATION" },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

// ── Private helpers ────────────────────────────────────────────────────────────

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold
    )
}

@Composable
private fun SelectableButton(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surface,
        contentColor = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                       else MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outlineVariant
        ),
        tonalElevation = if (selected) 0.dp else 1.dp,
        shadowElevation = if (selected) 0.dp else 1.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

private fun formatDateLong(date: LocalDate): String {
    val month = when (date.month) {
        Month.JANUARY -> "enero"
        Month.FEBRUARY -> "febrero"
        Month.MARCH -> "marzo"
        Month.APRIL -> "abril"
        Month.MAY -> "mayo"
        Month.JUNE -> "junio"
        Month.JULY -> "julio"
        Month.AUGUST -> "agosto"
        Month.SEPTEMBER -> "septiembre"
        Month.OCTOBER -> "octubre"
        Month.NOVEMBER -> "noviembre"
        Month.DECEMBER -> "diciembre"
    }
    return "${date.dayOfMonth} de $month de ${date.year}"
}

