package com.oppositrack.presentation.template.list

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Color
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

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Plantillas de Entrenamiento") },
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
                            onDeleteClick = {
                                viewModel.onEvent(TemplateListEvent.DeleteTemplate(template.id))
                            }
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
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Header with title and menu
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = template.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Box {
                    IconButton(onClick = { showMenu = true }) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "Más opciones"
                        )
                    }

                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Asignar a clientes") },
                            onClick = {
                                showMenu = false
                                onAssignClick()
                            },
                            leadingIcon = {
                                Icon(Icons.Default.PersonAdd, null)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Eliminar") },
                            onClick = {
                                showMenu = false
                                onDeleteClick()
                            },
                            leadingIcon = {
                                Icon(Icons.Default.Delete, null)
                            }
                        )
                    }
                }
            }

            // Description
            if (template.description.isNotBlank()) {
                Text(
                    text = template.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Chips row
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Category chip
                AssistChip(
                    onClick = {},
                    label = { Text(template.category.displayName(), style = MaterialTheme.typography.labelSmall) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Category,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                )

                // Difficulty indicator — colored dot
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .background(
                            color = when (template.difficulty) {
                                TemplateDifficulty.BEGINNER -> Color(0xFF059669)
                                TemplateDifficulty.INTERMEDIATE -> Color(0xFFF59E0B)
                                TemplateDifficulty.ADVANCED -> Color(0xFFEF4444)
                            },
                            shape = CircleShape
                        )
                )

                // Exercises count
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.FitnessCenter,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${template.exerciseCount} ejercicios",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Duration
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Schedule,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${template.estimatedDuration} min",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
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

