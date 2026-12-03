package com.oppositrack.presentation.trainer.training

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.LibraryBooks
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
 * Visual design follows the same ActivityTypeCard pattern as SelectTrainingTypeScreen:
 * each option is a card with a colored icon badge, title, and description.
 *
 * Flow:
 *  1. Select assignment target: Cliente / Grupo  (two side-by-side cards)
 *  2. Select the specific client or group via dropdown
 *  3. Select creation mode: Plantilla / Desde cero / Simulación  (three stacked cards)
 *  4. Confirm → navigation to the appropriate next screen
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateTrainerTrainingScreen(
    selectedDate: LocalDate,
    clients: List<User>,
    groups: List<TrainerGroup>,
    emptyGroupIds: Set<String> = emptySet(),
    onNavigateBack: () -> Unit,
    onTemplateSelected: (clientId: String) -> Unit,
    onGroupTemplateSelected: (groupId: String) -> Unit,
    onBlankSelected: (clientId: String) -> Unit,
    onGroupBlankSelected: (groupId: String) -> Unit,
    onTestSimulationSelected: (clientId: String) -> Unit,
    onGroupTestSimulationSelected: (groupId: String) -> Unit
) {
    var assignmentType by remember { mutableStateOf<String?>(null) }   // "CLIENT" | "GROUP"
    var selectedClient by remember { mutableStateOf<User?>(null) }
    var selectedGroup by remember { mutableStateOf<TrainerGroup?>(null) }
    var selectedCreationMode by remember { mutableStateOf<String?>(null) } // "TEMPLATE" | "BLANK" | "TEST_SIMULATION"
    var expandedClient by remember { mutableStateOf(false) }
    var expandedGroup by remember { mutableStateOf(false) }

    val selectedGroupIsEmpty = selectedGroup != null && selectedGroup!!.id in emptyGroupIds

    val canConfirm = selectedCreationMode != null && !selectedGroupIsEmpty && when (assignmentType) {
        "CLIENT" -> selectedClient != null
        "GROUP"  -> selectedGroup != null
        else     -> false
    }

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
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                }
            )
        },
        bottomBar = {
            Surface(tonalElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = {
                        when (assignmentType) {
                            "CLIENT" -> selectedClient?.let { client ->
                                when (selectedCreationMode) {
                                    "TEMPLATE"        -> onTemplateSelected(client.id)
                                    "TEST_SIMULATION" -> onTestSimulationSelected(client.id)
                                    else              -> onBlankSelected(client.id)
                                }
                            }
                            "GROUP" -> selectedGroup?.let { group ->
                                when (selectedCreationMode) {
                                    "TEMPLATE"        -> onGroupTemplateSelected(group.id)
                                    "TEST_SIMULATION" -> onGroupTestSimulationSelected(group.id)
                                    else              -> onGroupBlankSelected(group.id)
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            // ── Sección 1: asignar a ──────────────────────────────────────
            SectionLabel("Asignar a")

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SelectableActivityCard(
                    icon = Icons.Default.Person,
                    accentColor = MaterialTheme.colorScheme.primary,
                    title = "Cliente",
                    description = "Asigna el entrenamiento a un cliente individual.",
                    selected = assignmentType == "CLIENT",
                    onClick = { assignmentType = "CLIENT"; selectedGroup = null },
                    modifier = Modifier.fillMaxWidth()
                )
                SelectableActivityCard(
                    icon = Icons.Default.Groups,
                    accentColor = MaterialTheme.colorScheme.secondary,
                    title = "Grupo",
                    description = "Asigna el entrenamiento a todos los miembros de un grupo.",
                    selected = assignmentType == "GROUP",
                    onClick = { assignmentType = "GROUP"; selectedClient = null },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // ── Selector de cliente ───────────────────────────────────────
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
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedClient) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, true)
                    )
                    ExposedDropdownMenu(
                        expanded = expandedClient,
                        onDismissRequest = { expandedClient = false }
                    ) {
                        clients.forEach { client ->
                            DropdownMenuItem(
                                text = { Text(client.name) },
                                onClick = { selectedClient = client; expandedClient = false }
                            )
                        }
                    }
                }
            }

            // ── Selector de grupo ─────────────────────────────────────────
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
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedGroup) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, true)
                    )
                    ExposedDropdownMenu(
                        expanded = expandedGroup,
                        onDismissRequest = { expandedGroup = false }
                    ) {
                        groups.forEach { group ->
                            val isEmpty = group.id in emptyGroupIds
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(
                                            text = group.name,
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.Medium,
                                            color = if (isEmpty) MaterialTheme.colorScheme.onSurfaceVariant
                                                    else MaterialTheme.colorScheme.onSurface
                                        )
                                        if (isEmpty) {
                                            Text(
                                                text = "Sin miembros",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.error
                                            )
                                        } else {
                                            group.description?.takeIf { it.isNotBlank() }?.let { desc ->
                                                Text(
                                                    text = desc,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                },
                                onClick = {
                                    if (!isEmpty) {
                                        selectedGroup = group
                                        expandedGroup = false
                                    }
                                },
                                enabled = !isEmpty
                            )
                        }
                    }
                }

                // Info chip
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
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = "El entrenamiento se asignará a todos los miembros del grupo",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }

                // Warning if selected group has no members
                if (selectedGroupIsEmpty) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Warning,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                text = "Este grupo no tiene miembros. Añade clientes antes de crear entrenamientos.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            }

            // ── Sección 2: tipo de entrenamiento ─────────────────────────
            SectionLabel("Tipo de entrenamiento")

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SelectableActivityCard(
                    icon = Icons.AutoMirrored.Filled.LibraryBooks,
                    accentColor = MaterialTheme.colorScheme.primary,
                    title = "Desde plantilla",
                    description = "Usa una de tus plantillas guardadas como base del entrenamiento.",
                    selected = selectedCreationMode == "TEMPLATE",
                    onClick = { selectedCreationMode = "TEMPLATE" },
                    modifier = Modifier.fillMaxWidth()
                )
                SelectableActivityCard(
                    icon = Icons.Default.Add,
                    accentColor = MaterialTheme.colorScheme.tertiary,
                    title = "Desde cero",
                    description = "Crea un entrenamiento personalizado con los ejercicios que elijas.",
                    selected = selectedCreationMode == "BLANK",
                    onClick = { selectedCreationMode = "BLANK" },
                    modifier = Modifier.fillMaxWidth()
                )
                SelectableActivityCard(
                    icon = Icons.AutoMirrored.Filled.Assignment,
                    accentColor = MaterialTheme.colorScheme.secondary,
                    title = "Simulación de prueba",
                    description = "Simula una prueba física oficial de la oposición del cliente.",
                    selected = selectedCreationMode == "TEST_SIMULATION",
                    onClick = { selectedCreationMode = "TEST_SIMULATION" },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

// ── Private composables ────────────────────────────────────────────────────────

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold
    )
}

/**
 * Activity-type card with colored icon badge, title, description and selected state.
 * Matches the visual language of SelectTrainingTypeScreen's ActivityTypeCard.
 */
@Composable
private fun SelectableActivityCard(
    icon: ImageVector,
    accentColor: Color,
    title: String,
    description: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val shape = MaterialTheme.shapes.medium

    ElevatedCard(
        onClick = onClick,
        modifier = modifier.then(
            if (selected) Modifier.border(2.dp, primary, shape) else Modifier
        ),
        shape = shape,
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = if (selected) 0.dp else 2.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                             else MaterialTheme.colorScheme.surface
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Colored icon badge
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accentColor.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                    tint = accentColor
                )
            }

            // Title + description
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2
                )
            }

            // Selected indicator vs chevron
            if (selected) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                    tint = primary
                )
            } else {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun formatDateLong(date: LocalDate): String {
    val month = when (date.month) {
        Month.JANUARY   -> "enero"
        Month.FEBRUARY  -> "febrero"
        Month.MARCH     -> "marzo"
        Month.APRIL     -> "abril"
        Month.MAY       -> "mayo"
        Month.JUNE      -> "junio"
        Month.JULY      -> "julio"
        Month.AUGUST    -> "agosto"
        Month.SEPTEMBER -> "septiembre"
        Month.OCTOBER   -> "octubre"
        Month.NOVEMBER  -> "noviembre"
        Month.DECEMBER  -> "diciembre"
    }
    return "${date.day} de $month de ${date.year}"
}
