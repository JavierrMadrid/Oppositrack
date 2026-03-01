package com.oppositrack.presentation.opposition

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oppositrack.domain.model.Gender
import com.oppositrack.domain.model.Opposition
import com.oppositrack.domain.model.OppositionCategory
import com.oppositrack.domain.model.PhysicalTest
import com.oppositrack.domain.model.getPassingCriteria
import com.oppositrack.presentation.components.ModernCard
import com.oppositrack.presentation.theme.ButtonShape
import org.koin.compose.koinInject

/**
 * Screen to select opposition for CLIENT users
 *
 * Features:
 * - Dropdown/List selector of all oppositions
 * - When an opposition is selected, show its physical tests
 * - Confirm button to save selection
 * - Navigate back on success
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelectOppositionScreen(
    viewModel: SelectOppositionViewModel = koinInject(),
    onNavigateBack: (() -> Unit)? = null
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var infoDismissed by remember { mutableStateOf(false) }
    var showInfoDialog by remember { mutableStateOf(false) }

    // Recargar datos cuando se muestra la pantalla
    LaunchedEffect(Unit) {
        viewModel.onEvent(SelectOppositionEvent.Refresh)
    }

    // Navigate back when selection is confirmed
    LaunchedEffect(state.selectionConfirmed) {
        if (state.selectionConfirmed) {
            onNavigateBack?.invoke()
        }
    }

    if (showInfoDialog) {
        OppositionInfoDialog(onDismiss = { showInfoDialog = false })
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Seleccionar Oposición") },
                navigationIcon = {
                    IconButton(onClick = { onNavigateBack?.invoke() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                },
                actions = {
                    IconButton(onClick = { showInfoDialog = true }) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = "Información sobre las oposiciones"
                        )
                    }
                }
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            when {
                state.isLoading -> {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
                state.error != null && !state.hasOppositions -> {
                    ErrorContent(
                        error = state.error!!,
                        onRetry = { viewModel.onEvent(SelectOppositionEvent.Refresh) }
                    )
                }
                !state.hasOppositions -> {
                    EmptyStateContent()
                }
                !infoDismissed -> {
                    OppositionInfoContent(
                        onContinue = { infoDismissed = true }
                    )
                }
                else -> {
                    SelectOppositionContent(
                        state = state,
                        onEvent = viewModel::onEvent
                    )
                }
            }
        }
    }
}

private const val OPPOSITION_INFO_TEXT =
    "La información sobre oposiciones, pruebas físicas y requisitos mínimos que se muestra en " +
    "esta aplicación se obtiene de los organismos convocantes oficiales (BOE, boletines " +
    "autonómicos y páginas web institucionales). Nuestro equipo la revisa y actualiza " +
    "periódicamente; sin embargo, los procesos selectivos pueden modificarse en cualquier " +
    "momento mediante nuevas órdenes ministeriales, resoluciones o circulares, por lo que " +
    "podría existir alguna diferencia con la convocatoria actualmente vigente.\n\n" +
    "Te recomendamos verificar siempre los requisitos en la convocatoria oficial " +
    "correspondiente antes de tomar cualquier decisión.\n\n" +
    "Si detectas alguna discrepancia o tienes información más actualizada, no dudes en " +
    "comunicárnosla. Puedes contactar con el equipo de soporte de Oppositrack a través de " +
    "Ajustes → Contacto."

/**
 * Full-screen informative message shown before the user makes any selection
 */
@Composable
private fun OppositionInfoContent(
    onContinue: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(16.dp))

        Icon(
            imageVector = Icons.Default.Info,
            contentDescription = null,
            modifier = Modifier.size(56.dp),
            tint = MaterialTheme.colorScheme.primary
        )

        Text(
            text = "Información importante",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant
            )
        ) {
            Text(
                text = OPPOSITION_INFO_TEXT,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp),
                textAlign = TextAlign.Start
            )
        }

        Button(
            onClick = onContinue,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = ButtonShape
        ) {
            Text(
                text = "Entendido, continuar",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

/**
 * Dialog showing the opposition info message (triggered from the TopBar info button)
 */
@Composable
private fun OppositionInfoDialog(
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = { Text("Sobre la información de oposiciones") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 300.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = OPPOSITION_INFO_TEXT,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cerrar")
            }
        }
    )
}

/**
 * Main content with opposition selector and tests list
 */
@Composable
private fun SelectOppositionContent(
    state: SelectOppositionState,
    onEvent: (SelectOppositionEvent) -> Unit
) {
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Instructions
        Text(
            text = "Selecciona el tipo de oposición, la oposición específica, tu género y tu tramo de edad",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // Category selector dropdown
        CategoryDropdown(
            selectedCategory = state.selectedCategory,
            onSelect = { category ->
                onEvent(SelectOppositionEvent.SelectCategory(category))
            }
        )

        // Opposition selector dropdown (filtered by category)
        OppositionDropdown(
            oppositions = state.filteredOppositions,
            selectedOpposition = state.selectedOpposition,
            enabled = state.selectedCategory != null,
            onSelect = { opposition ->
                onEvent(SelectOppositionEvent.SelectOpposition(opposition))
            }
        )

        // Gender and age selectors side by side
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GenderDropdown(
                modifier = Modifier.weight(1f),
                selectedGender = state.selectedGender,
                onSelect = { gender ->
                    onEvent(SelectOppositionEvent.SelectGender(gender))
                }
            )
            AgeDropdown(
                modifier = Modifier.weight(1f),
                selectedAge = state.selectedAge,
                onSelect = { age ->
                    onEvent(SelectOppositionEvent.SelectAge(age))
                }
            )
        }

        // Physical tests list (if opposition selected)
        if (state.selectedOpposition != null) {
            PhysicalTestsList(
                tests = state.physicalTests,
                selectedGender = state.selectedGender,
                selectedAge = state.selectedAge,
                isLoading = state.isLoadingTests
            )
        }

        // Error message (if any)
        if (state.error != null && state.hasOppositions) {
            Text(
                text = state.error,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(vertical = 8.dp)
            )
        }

        // Warning when trying to change opposition with existing trainings
        if (state.hasExistingTrainings &&
            state.selectedOpposition != null &&
            state.selectedOpposition.id != state.currentOppositionId) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "No puedes cambiar de oposición porque ya tienes entrenamientos registrados",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
        }

        // Confirm button
        Button(
            onClick = { onEvent(SelectOppositionEvent.ConfirmSelection) },
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            enabled = state.canConfirm,
            shape = ButtonShape
        ) {
            if (state.isSaving) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = MaterialTheme.colorScheme.onPrimary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Guardando...")
            } else {
                Icon(Icons.Default.Check, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Confirmar Selección",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

/**
 * Dropdown selector for category
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CategoryDropdown(
    selectedCategory: OppositionCategory?,
    onSelect: (OppositionCategory?) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val categories = OppositionCategory.entries

    ModernCard(
        onClick = { expanded = true }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Tipo de Oposición",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = selectedCategory?.let { getCategoryDisplayName(it) } ?: "Seleccionar...",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    color = if (selectedCategory != null) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }

            Icon(
                imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Dropdown menu
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.fillMaxWidth(0.9f)
        ) {
            categories.forEach { category ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = getCategoryDisplayName(category),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium
                        )
                    },
                    onClick = {
                        onSelect(category)
                        expanded = false
                    },
                    leadingIcon = {
                        if (category == selectedCategory) {
                            Icon(
                                Icons.Default.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                )
            }
        }
    }
}

/**
 * Dropdown selector for oppositions
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OppositionDropdown(
    oppositions: List<Opposition>,
    selectedOpposition: Opposition?,
    enabled: Boolean = true,
    onSelect: (Opposition) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    ModernCard(
        onClick = { if (enabled) expanded = true }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Oposición",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = selectedOpposition?.name ?: if (enabled) "Seleccionar..." else "Primero selecciona tipo",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    color = if (selectedOpposition != null) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (enabled) 1f else 0.5f)
                    }
                )
            }

            Icon(
                imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Dropdown menu
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.fillMaxWidth(0.9f)
        ) {
            oppositions.forEach { opposition ->
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(
                                text = opposition.name,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = opposition.category.name,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    onClick = {
                        onSelect(opposition)
                        expanded = false
                    },
                    leadingIcon = {
                        if (opposition.id == selectedOpposition?.id) {
                            Icon(
                                Icons.Default.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                )
            }
        }
    }
}

/**
 * List of physical tests for selected opposition
 */
@Composable
private fun PhysicalTestsList(
    tests: List<PhysicalTest>,
    selectedGender: Gender?,
    selectedAge: Int?,
    isLoading: Boolean
) {
    ModernCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.FitnessCenter,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Pruebas Físicas",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }

            HorizontalDivider()

            // Loading state
            if (isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(100.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(32.dp))
                }
            }
            // Tests list
            else if (tests.isNotEmpty()) {
                tests.forEach { test ->
                    PhysicalTestItem(
                        test = test,
                        selectedGender = selectedGender,
                        selectedAge = selectedAge
                    )
                }
            }
            // Empty state
            else {
                Text(
                    text = "No hay pruebas físicas disponibles",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 16.dp)
                )
            }
        }
    }
}

/**
 * Individual physical test item (read-only)
 */
@Composable
private fun PhysicalTestItem(
    test: PhysicalTest,
    selectedGender: Gender?,
    selectedAge: Int?
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        // Bullet point
        Icon(
            imageVector = Icons.Default.Circle,
            contentDescription = null,
            modifier = Modifier.size(8.dp).padding(top = 6.dp),
            tint = MaterialTheme.colorScheme.primary
        )

        // Test details
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = test.name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )
            if (!test.description.isNullOrBlank()) {
                Text(
                    text = test.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Passing criteria (if gender is selected; age refines the value if ranges are available)
        if (selectedGender != null) {
            val criteria = test.getPassingCriteria(selectedGender, selectedAge)
            if (criteria != null) {
                Text(
                    text = formatPassingCriteriaShort(criteria, test.measurementUnit),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.End
                )
            }
        }
    }
}

/**
 * Dropdown selector for gender
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GenderDropdown(
    selectedGender: Gender?,
    onSelect: (Gender?) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    val genders = Gender.entries

    ModernCard(
        modifier = modifier,
        onClick = { expanded = true }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Género",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = selectedGender?.let { getGenderDisplayName(it) } ?: "Seleccionar...",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    color = if (selectedGender != null) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }

            Icon(
                imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Dropdown menu
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.fillMaxWidth(0.9f)
        ) {
            genders.forEach { gender ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = getGenderDisplayName(gender),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium
                        )
                    },
                    onClick = {
                        onSelect(gender)
                        expanded = false
                    },
                    leadingIcon = {
                        if (gender == selectedGender) {
                            Icon(
                                Icons.Default.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                )
            }
        }
    }
}

/**
 * Age brackets used in Spanish opposition physical tests.
 * Each entry: first = label shown in the combo, second = Int stored in profile
 * (the lower bound of the bracket, used to match ageRanges in passing_criteria).
 */
private val AGE_BRACKETS: List<Pair<String, Int>> = listOf(
    "Hasta 24 años"  to 18,
    "25 – 29 años"   to 25,
    "30 – 34 años"   to 30,
    "35 – 39 años"   to 35,
    "40 años o más"  to 40
)

/**
 * Dropdown selector for age bracket
 */
@Composable
private fun AgeDropdown(
    selectedAge: Int?,
    onSelect: (Int?) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedLabel = AGE_BRACKETS.find { it.second == selectedAge }?.first

    ModernCard(
        modifier = modifier,
        onClick = { expanded = true }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Edad",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = selectedLabel ?: "Seleccionar...",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    color = if (selectedAge != null) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }

            Icon(
                imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            AGE_BRACKETS.forEach { (label, age) ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium
                        )
                    },
                    onClick = {
                        onSelect(age)
                        expanded = false
                    },
                    leadingIcon = {
                        if (age == selectedAge) {
                            Icon(
                                Icons.Default.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                )
            }
        }
    }
}

/**
 * Get display name for category
 */
private fun getCategoryDisplayName(category: OppositionCategory): String {
    return when (category) {
        OppositionCategory.POLICE -> "Policía Nacional"
        OppositionCategory.FIREFIGHTERS -> "Bomberos"
        OppositionCategory.CIVIL_GUARD -> "Guardia Civil"
        OppositionCategory.MILITARY -> "Ejército"
        OppositionCategory.PRISON_OFFICER -> "Instituciones Penitenciarias"
        OppositionCategory.LOCAL_POLICE -> "Policía Local"
        OppositionCategory.OTHER -> "Otras"
    }
}

/**
 * Get display name for gender
 */
private fun getGenderDisplayName(gender: Gender): String {
    return when (gender) {
        Gender.MALE -> "Masculino"
        Gender.FEMALE -> "Femenino"
    }
}

/**
 * Format passing criteria in short format for list display
 */
private fun formatPassingCriteriaShort(criteria: com.oppositrack.domain.model.PassingCriteria, unit: com.oppositrack.domain.model.TestUnit): String {
    return when {
        // If target value exists, use it
        criteria.targetValue != null -> formatTestValue(criteria.targetValue, unit)

        // If only minValue exists (minimum required)
        criteria.minValue != null -> {
            val formatted = formatTestValue(criteria.minValue, unit)
            when (unit) {
                com.oppositrack.domain.model.TestUnit.TIME -> "≤ $formatted"
                else -> "≥ $formatted"
            }
        }

        // If only maxValue exists (maximum allowed)
        criteria.maxValue != null -> {
            val formatted = formatTestValue(criteria.maxValue, unit)
            when (unit) {
                com.oppositrack.domain.model.TestUnit.TIME -> "≥ $formatted"
                else -> "≤ $formatted"
            }
        }

        else -> "N/A"
    }
}

/**
 * Format test value based on measurement unit (short format)
 */
private fun formatTestValue(value: Double, unit: com.oppositrack.domain.model.TestUnit): String {
    return when (unit) {
        com.oppositrack.domain.model.TestUnit.TIME -> {
            val totalSeconds = value.toInt()
            val hours = totalSeconds / 3600
            val minutes = (totalSeconds % 3600) / 60
            val seconds = totalSeconds % 60
            when {
                hours > 0 -> "${hours}h${minutes}m"
                minutes > 0 -> "${minutes}m${seconds}s"
                else -> "${seconds}s"
            }
        }
        com.oppositrack.domain.model.TestUnit.REPETITIONS -> "${value.toInt()}"
        com.oppositrack.domain.model.TestUnit.DISTANCE -> "${value.toInt()}m"
        com.oppositrack.domain.model.TestUnit.POINTS -> "${value.toInt()}pts"
        com.oppositrack.domain.model.TestUnit.CENTIMETERS -> "${value.toInt()}cm"
    }
}

/**
 * Empty state when no oppositions available
 */
@Composable
private fun EmptyStateContent() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.School,
            contentDescription = null,
            modifier = Modifier.size(80.dp),
            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
        )

        Text(
            text = "No hay oposiciones disponibles",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )

        Text(
            text = "Contacta con el administrador para que añada oposiciones al sistema",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * Error content with retry button
 */
@Composable
private fun ErrorContent(
    error: String,
    onRetry: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Icon(
            imageVector = Icons.Default.Error,
            contentDescription = null,
            modifier = Modifier.size(64.dp),
            tint = MaterialTheme.colorScheme.error
        )

        Text(
            text = "Error al cargar oposiciones",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )

        Text(
            text = error,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Button(
            onClick = onRetry,
            shape = ButtonShape
        ) {
            Icon(imageVector = Icons.Default.Refresh, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Reintentar")
        }
    }
}
