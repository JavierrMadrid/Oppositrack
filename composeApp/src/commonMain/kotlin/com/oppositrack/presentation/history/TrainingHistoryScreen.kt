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
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.TrainingType
import com.oppositrack.presentation.components.TrainingCard
import com.oppositrack.presentation.theme.ButtonShape
import com.oppositrack.presentation.util.ShareFile
import com.oppositrack.presentation.util.rememberFileShareLauncher
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * Historial de entrenamientos de un cliente (vista del entrenador).
 *
 * Muestra los entrenamientos con filtros de grupo, tipo y búsqueda por título.
 * La paginación es de servidor: se piden 10 por página con scroll infinito y el
 * contador usa el total que devuelve el servidor.
 *
 * La exportación CSV se solicita al ViewModel, que deja el contenido en
 * [TrainingHistoryState.exportCsv]. Aquí se envuelve en un [ShareFile] y se
 * comparte como archivo adjunto, no como texto pegado.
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
    val shareFile = rememberFileShareLauncher()

    val shouldLoadMore by remember {
        derivedStateOf {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            lastVisible >= state.displayedTrainings.size - 3 &&
                state.hasMorePages &&
                !state.isLoading &&
                !state.isLoadingMore
        }
    }
    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) viewModel.onEvent(TrainingHistoryEvent.LoadMore)
    }

    // El ViewModel prepara el CSV; aquí solo se abre la hoja de compartir con
    // el archivo ya construido (P-22: adjunto .csv, no texto).
    LaunchedEffect(state.exportCsv, state.exportFileName) {
        val csv = state.exportCsv
        val fileName = state.exportFileName
        if (csv != null && fileName != null) {
            shareFile(
                ShareFile(
                    name = fileName,
                    mimeType = "text/csv",
                    bytes = csv.encodeToByteArray()
                )
            )
            viewModel.onEvent(TrainingHistoryEvent.ShareConsumed)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Historial de Entrenamientos") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { viewModel.onEvent(TrainingHistoryEvent.ExportRequested) },
                        enabled = state.displayedTrainings.isNotEmpty() && !state.isExporting
                    ) {
                        if (state.isExporting) {
                            CircularProgressIndicator(
                                modifier = Modifier
                                    .size(20.dp)
                                    .semantics { contentDescription = "Preparando la exportación" },
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                Icons.Default.Share,
                                contentDescription = "Exportar historial de entrenamientos en CSV"
                            )
                        }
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
                    onValueChange = {
                        query = it
                        viewModel.onEvent(TrainingHistoryEvent.Search(it))
                    },
                    label = { Text("Buscar por nombre") },
                    leadingIcon = { Icon(Icons.Default.Search, null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = {
                                query = ""
                                viewModel.onEvent(TrainingHistoryEvent.Search(""))
                            }) {
                                Icon(Icons.Default.Close, "Limpiar")
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = ButtonShape
                )
            }

            // Training type filter chips
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = state.selectedType == null,
                            onClick = { viewModel.onEvent(TrainingHistoryEvent.FilterByType(null)) },
                            label = { Text("Todos") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = state.selectedType == TrainingType.FREE,
                            onClick = { viewModel.onEvent(TrainingHistoryEvent.FilterByType(TrainingType.FREE)) },
                            label = { Text("Libre") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = state.selectedType == TrainingType.TEST_SIMULATION,
                            onClick = { viewModel.onEvent(TrainingHistoryEvent.FilterByType(TrainingType.TEST_SIMULATION)) },
                            label = { Text("Simulación") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = state.selectedType == TrainingType.TRAINER_ASSIGNED,
                            onClick = { viewModel.onEvent(TrainingHistoryEvent.FilterByType(TrainingType.TRAINER_ASSIGNED)) },
                            label = { Text("Asignado") }
                        )
                    }
                }
            }

            // Group filter chips (only if client belongs to multiple groups)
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
                    text = "${state.totalCount ?: state.displayedTrainings.size} entrenamientos",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
            }

            // Error al cargar otra página o al exportar, sin ocultar lo ya cargado
            val inlineError = state.error
            if (inlineError != null && state.displayedTrainings.isNotEmpty()) {
                item {
                    Text(
                        text = inlineError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }
            }

            // Training list
            when {
                state.isLoading && state.displayedTrainings.isEmpty() -> {
                    item {
                        Box(
                            Modifier.fillMaxWidth().padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                }
                state.error != null && state.displayedTrainings.isEmpty() -> {
                    item {
                        Text(
                            text = state.error!!,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
                state.displayedTrainings.isEmpty() -> {
                    item {
                        Box(
                            Modifier.fillMaxWidth().padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No hay entrenamientos",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                else -> {
                    items(state.displayedTrainings, key = { it.id }) { training ->
                        TrainingHistoryCard(
                            training = training,
                            onClick = { onNavigateToTrainingDetail?.invoke(training.id, false) }
                        )
                    }
                }
            }

            // Loading more indicator
            if (state.isLoadingMore) {
                item {
                    Box(
                        Modifier.fillMaxWidth().padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                    }
                }
            }
        }
    }
}

/**
 * Training card variant for history – shows the date prominently above the standard card
 */
@Composable
private fun TrainingHistoryCard(
    training: Training,
    onClick: () -> Unit
) {
    val localDate = training.scheduledDate
        .toLocalDateTime(TimeZone.currentSystemDefault()).date
    val dateText = formatHistoryDate(localDate)

    Column {
        Text(
            text = dateText,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(bottom = 4.dp)
        )
        // Pantalla de historial: vista del entrenador, nunca sello de cliente.
        TrainingCard(training = training, isTrainerView = true, onClick = onClick)
    }
}

/**
 * Format date as "dd MMM yyyy" (e.g. "24 feb. 2026")
 */
private fun formatHistoryDate(date: kotlinx.datetime.LocalDate): String {
    val month = when (date.month) {
        Month.JANUARY -> "ene."
        Month.FEBRUARY -> "feb."
        Month.MARCH -> "mar."
        Month.APRIL -> "abr."
        Month.MAY -> "may."
        Month.JUNE -> "jun."
        Month.JULY -> "jul."
        Month.AUGUST -> "ago."
        Month.SEPTEMBER -> "sep."
        Month.OCTOBER -> "oct."
        Month.NOVEMBER -> "nov."
        Month.DECEMBER -> "dic."
    }
    return "${date.day} $month ${date.year}"
}

