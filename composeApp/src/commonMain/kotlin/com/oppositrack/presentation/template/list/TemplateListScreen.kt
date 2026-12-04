package com.oppositrack.presentation.template.list

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.oppositrack.domain.model.TemplateCategory
import com.oppositrack.domain.model.TemplateDifficulty
import com.oppositrack.domain.model.TrainingTemplate
import com.oppositrack.presentation.components.ModernCard

/**
 * Template List Screen (TRAINER role)
 * Shows all training templates created by the trainer
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TemplateListScreen(
    viewModel: TemplateListViewModel,
    onNavigateToCreateTemplate: () -> Unit,
    onNavigateToTemplateDetail: (String) -> Unit,
    onNavigateToAssignTemplate: (String) -> Unit,
    onNavigateBack: () -> Unit
) {
    val state by viewModel.state.collectAsState()
    // Borrado pendiente de confirmación: nunca se elimina con un solo toque
    var pendingDelete by remember { mutableStateOf<TrainingTemplate?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Plantillas de Entrenamiento",
                        modifier = Modifier.semantics { heading() }
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onNavigateToCreateTemplate,
                containerColor = MaterialTheme.colorScheme.primary
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "Crear plantilla"
                )
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            // Search bar
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = {
                    viewModel.onEvent(TemplateListEvent.SearchQueryChanged(it))
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                placeholder = { Text("Buscar plantillas...") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null
                    )
                },
                singleLine = true
            )

            // Category filter chips
            LazyColumn(
                modifier = Modifier.fillMaxSize()
            ) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = state.selectedCategory == null,
                            onClick = {
                                viewModel.onEvent(TemplateListEvent.FilterByCategory(null))
                            },
                            label = { Text("Todas") }
                        )
                        TemplateCategory.entries.forEach { category ->
                            FilterChip(
                                selected = state.selectedCategory == category.name,
                                onClick = {
                                    viewModel.onEvent(
                                        TemplateListEvent.FilterByCategory(category.name)
                                    )
                                },
                                label = { Text(category.displayName()) }
                            )
                        }
                    }
                }

                // Loading state
                if (state.isLoading) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                }

                // Error state
                state.error?.let { error ->
                    item {
                        Text(
                            text = error,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }

                // Empty state
                if (!state.isLoading && state.templates.isEmpty()) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.FitnessCenter,
                                contentDescription = null,
                                modifier = Modifier.size(64.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "No hay plantillas",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Crea tu primera plantilla de entrenamiento",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Templates list grouped by category
                val filteredTemplates = state.templates.filter { template ->
                    val matchesSearch = state.searchQuery.isBlank() ||
                            template.name.contains(state.searchQuery, ignoreCase = true) ||
                            template.description.contains(state.searchQuery, ignoreCase = true)

                    val matchesCategory = state.selectedCategory == null ||
                            template.category.name == state.selectedCategory

                    matchesSearch && matchesCategory
                }

                // Group templates by category
                val groupedTemplates = filteredTemplates.groupBy { it.category }

                groupedTemplates.forEach { (category, templates) ->
                    item(key = "category_${category.name}") {
                        // Category header
                        Text(
                            text = category.displayName(),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                        )
                    }

                    items(templates, key = { template -> template.id }) { template ->
                        TemplateCard(
                            template = template,
                            onCardClick = {
                                viewModel.onEvent(TemplateListEvent.NavigateToTemplateDetail(template.id))
                                onNavigateToTemplateDetail(template.id)
                            },
                            onAssignClick = {
                                viewModel.onEvent(TemplateListEvent.NavigateToAssignTemplate(template.id))
                                onNavigateToAssignTemplate(template.id)
                            },
                            onDeleteClick = { pendingDelete = template }
                        )
                    }
                }

                // Bottom spacer for FAB
                item {
                    Spacer(modifier = Modifier.height(80.dp))
                }
            }
        }
    }

    // Confirmación de borrado de la plantilla
    pendingDelete?.let { template ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            icon = {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = { Text("Eliminar plantilla") },
            text = {
                Text(
                    "¿Seguro que quieres eliminar \"${template.name}\"? " +
                        "Esta acción no se puede deshacer."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.onEvent(TemplateListEvent.DeleteTemplate(template.id))
                        pendingDelete = null
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("Eliminar")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

/**
 * Template card component
 */
@Composable
private fun TemplateCard(
    template: TrainingTemplate,
    onCardClick: () -> Unit,
    onAssignClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }

    ModernCard(
        onClick = onCardClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // Header with title and menu
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = template.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (template.description.isNotBlank()) {
                        Text(
                            text = template.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Box {
                    IconButton(onClick = { showMenu = true }) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "Más opciones",
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "Eliminar",
                                    color = MaterialTheme.colorScheme.error
                                )
                            },
                            onClick = {
                                showMenu = false
                                onDeleteClick()
                            },
                            leadingIcon = {
                                Icon(
                                    Icons.Default.Delete,
                                    null,
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        )
                    }
                }
            }

            // Metadata row: category chip + difficulty + exercises + duration
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Category chip (compact)
                SuggestionChip(
                    onClick = {},
                    label = { Text(template.category.displayName(), style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.height(24.dp)
                )

                // Difficulty dot
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .background(
                            color = when (template.difficulty) {
                                TemplateDifficulty.BEGINNER     -> MaterialTheme.colorScheme.tertiary
                                TemplateDifficulty.INTERMEDIATE -> MaterialTheme.colorScheme.secondary
                                TemplateDifficulty.ADVANCED     -> MaterialTheme.colorScheme.error
                            },
                            shape = CircleShape
                        )
                )

                // Exercises count
                Icon(
                    imageVector = Icons.Default.FitnessCenter,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${template.exerciseCount} ej.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Duration
                Icon(
                    imageVector = Icons.Default.Schedule,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${template.estimatedDuration} min",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Acción visible y descubrible: asignar la plantilla
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(
                    onClick = onAssignClick,
                    modifier = Modifier.semantics {
                        contentDescription = "Asignar plantilla a clientes o grupos"
                    }
                ) {
                    Icon(
                        imageVector = Icons.Default.PersonAdd,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Asignar")
                }
            }
        }
    }
}

/**
 * Extension functions for display names
 */
private fun TemplateCategory.displayName(): String = when (this) {
    TemplateCategory.CARDIO -> "Cardio"
    TemplateCategory.STRENGTH -> "Fuerza"
    TemplateCategory.FLEXIBILITY -> "Flexibilidad"
    TemplateCategory.TEST_SIMULATION -> "Simulación"
    TemplateCategory.MIXED -> "Mixto"
}

private fun TemplateDifficulty.displayName(): String = when (this) {
    TemplateDifficulty.BEGINNER -> "Principiante"
    TemplateDifficulty.INTERMEDIATE -> "Intermedio"
    TemplateDifficulty.ADVANCED -> "Avanzado"
}

