package com.oppositrack.presentation.history

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oppositrack.domain.model.TestResult
import com.oppositrack.presentation.components.ModernCard
import com.oppositrack.presentation.util.buildResultsCsv
import com.oppositrack.presentation.util.rememberShareLauncher
import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * Paginated test result history screen.
 *
 * Shows all recorded test results for the client with optional test filter.
 * Loads 10 at a time with infinite scroll.
 *
 * @param clientId If null, shows current user's results.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResultHistoryScreen(
    clientId: String?,
    onNavigateBack: () -> Unit
) {
    val viewModel = koinViewModel<ResultHistoryViewModel> { parametersOf(clientId) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val share = rememberShareLauncher()

    // Infinite scroll trigger
    val shouldLoadMore by remember {
        derivedStateOf {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            lastVisible >= state.displayedResults.size - 3 && state.hasMorePages && !state.isLoading
        }
    }
    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) viewModel.onEvent(ResultHistoryEvent.LoadMore)
    }

    // Unique test IDs for filter chips
    val uniqueTests = remember(state.allResults) {
        state.allResults.map { it.physicalTestId }.distinct()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Historial de Resultados") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver")
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            val csv = buildResultsCsv(
                                results = state.filteredResults,
                                testNames = state.testNames
                            )
                            val count = state.filteredResults.size
                            val countLabel = if (count == 1) "1 resultado" else "$count resultados"
                            share(
                                "CSV de resultados — Oppositrack\n" +
                                    "$countLabel\n\n" +
                                    csv
                            )
                        },
                        enabled = state.filteredResults.isNotEmpty()
                    ) {
                        Icon(
                            Icons.Default.Share,
                            contentDescription = "Exportar historial de resultados en CSV"
                        )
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
            // Test filter chips (only if multiple tests present)
            if (uniqueTests.size > 1) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = state.selectedTestId == null,
                                onClick = { viewModel.onEvent(ResultHistoryEvent.FilterByTest(null)) },
                                label = { Text("Todas") }
                            )
                        }
                        items(uniqueTests.size) { index ->
                            val testId = uniqueTests[index]
                            FilterChip(
                                selected = state.selectedTestId == testId,
                                onClick = { viewModel.onEvent(ResultHistoryEvent.FilterByTest(testId)) },
                                label = { Text(state.testNames[testId] ?: "Prueba ${index + 1}") }
                            )
                        }
                    }
                }
            }

            // Results count
            item {
                Text(
                    text = "${state.filteredResults.size} resultados",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
            }

            // Results list
            when {
                state.isLoading && state.displayedResults.isEmpty() -> {
                    item {
                        Box(
                            Modifier.fillMaxWidth().padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                }
                state.error != null && state.displayedResults.isEmpty() -> {
                    item {
                        Text(
                            text = state.error!!,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
                state.displayedResults.isEmpty() -> {
                    item {
                        Box(
                            Modifier.fillMaxWidth().padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No hay resultados registrados",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                else -> {
                    items(state.displayedResults, key = { it.id }) { result ->
                        ResultCard(
                            result = result,
                            testName = state.testNames[result.physicalTestId]
                        )
                    }
                }
            }

            // Loading more indicator
            if (state.isLoading && state.displayedResults.isNotEmpty()) {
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

@Composable
private fun ResultCard(result: TestResult, testName: String? = null) {
    ModernCard() {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            // Test name header
            if (!testName.isNullOrBlank()) {
                Text(
                    text = testName,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = formatResultDate(result.recordedDate),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                    if (!result.notes.isNullOrBlank()) {
                        Text(
                            text = result.notes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = formatResultValue(result.value),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = if (result.passed) "Aprobado" else "No aprobado",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (result.passed) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.error
                        }
                    )
                }
            }
        }
    }
}

private fun formatResultDate(instant: kotlin.time.Instant): String {
    val local = instant.toLocalDateTime(TimeZone.currentSystemDefault())
    return "${local.day.toString().padStart(2, '0')}/" +
            "${local.month.number.toString().padStart(2, '0')}/" +
            "${local.year}"
}

private fun formatResultValue(value: Double): String {
    if (value == kotlin.math.floor(value)) return value.toInt().toString()
    val rounded = kotlin.math.round(value * 100) / 100.0
    val intPart = rounded.toInt()
    val decPart = kotlin.math.round((rounded - intPart) * 100).toInt()
    return "$intPart.${decPart.toString().padStart(2, '0')}"
}
