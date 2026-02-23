package com.oppositrack.presentation.history

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oppositrack.domain.model.TrainingType
import com.oppositrack.presentation.components.TrainingCard
import com.oppositrack.presentation.theme.ButtonShape
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * Paginated training history screen (trainer view of a specific client).
 *
 * Shows all trainings for the client with filters:
 * - Training type chips (ALL / LIBRE / SIMULACIÓN / ASIGNADO)
 * - Group filter dropdown
 * - Search box by title
 *
 * Loads 10 at a time with infinite scroll.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrainingHistoryScreen(
    clientId: String,
    onNavigateBack: () -> Unit,
    onNavigateToTrainingDetail: ((String, Boolean) -> Unit)? = null
) {
    val viewModel = koinViewModel<TrainingHistoryViewModel> { parametersOf(clientId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()

    // Trigger loadMore when reaching near the bottom
    val shouldLoadMore by remember {
        derivedStateOf {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            lastVisible >= state.displayedTrainings.size - 3 && state.hasMorePages && !state.isLoading
        }
    }
    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) viewModel.onEvent(TrainingHistoryEvent.LoadMore)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Historial de Entrenamientos") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver")
                    }
                }
            )
        }
    ) { paddingValues ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().padding(paddingValues),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Search bar
            item {
                var query by remember { mutableStateOf(state.searchQuery) }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it; viewModel.onEvent(TrainingHistoryEvent.Search(it)) },
                    label = { Text("Buscar por nombre") },
                    leadingIcon = { Icon(Icons.Default.Search, null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = ""; viewModel.onEvent(TrainingHistoryEvent.Search("")) }) {
                                Icon(Icons.Default.Close, "Limpiar")
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = ButtonShape
                )
            }

            // Type filter chips
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val types: List<Pair<TrainingType?, String>> = listOf(
                        null to "Todos",
                        TrainingType.FREE to "Libre",
                        TrainingType.TEST_SIMULATION to "Simulación",
                        TrainingType.TRAINER_ASSIGNED to "Asignado"
                    )
                    items(types) { (type, label) ->
                        FilterChip(
                            selected = state.selectedType == type,
                            onClick = { viewModel.onEvent(TrainingHistoryEvent.FilterByType(type)) },
                            label = { Text(label) }
                        )
                    }
                }
            }

            // Group filter chips (if any groups)
            if (state.groups.isNotEmpty()) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = state.selectedGroupId == null,
                                onClick = { viewModel.onEvent(TrainingHistoryEvent.FilterByGroup(null)) },
                                label = { Text("Todos los grupos") }
                            )
                        }
                        items(state.groups) { group ->
                            FilterChip(
                                selected = state.selectedGroupId == group.id,
                                onClick = { viewModel.onEvent(TrainingHistoryEvent.FilterByGroup(group.id)) },
                                label = { Text(group.name) }
                            )
                        }
                    }
                }
            }

            // Results count
            item {
                Text(
                    text = "${state.filteredTrainings.size} entrenamientos",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
            }

            // Training list
            if (state.isLoading && state.displayedTrainings.isEmpty()) {
                item {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            } else if (state.error != null && state.displayedTrainings.isEmpty()) {
                item {
                    Text(
                        text = state.error!!,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else if (state.displayedTrainings.isEmpty()) {
                item {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = "No hay entrenamientos con los filtros aplicados",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(state.displayedTrainings, key = { it.id }) { training ->
                    TrainingCard(
                        training = training,
                        onClick = { onNavigateToTrainingDetail?.invoke(training.id, false) }
                    )
                }
            }

            // Loading more indicator
            if (state.isLoading && state.displayedTrainings.isNotEmpty()) {
                item {
                    Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                    }
                }
            }
        }
    }
}
