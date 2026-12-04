package com.oppositrack.presentation.history

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Comment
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
import com.oppositrack.domain.model.TestResult
import com.oppositrack.presentation.components.CommentComposer
import com.oppositrack.presentation.components.CommentItem
import com.oppositrack.presentation.components.ModernCard
import com.oppositrack.presentation.theme.Sizes
import com.oppositrack.presentation.theme.Spacing
import com.oppositrack.presentation.util.ShareFile
import com.oppositrack.presentation.util.rememberFileShareLauncher
import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * Historial de resultados de pruebas físicas.
 *
 * Muestra los resultados registrados del cliente con filtro opcional por
 * prueba. La paginación es de servidor: se piden 10 por página con scroll
 * infinito y el contador usa el total que devuelve el servidor.
 *
 * La exportación CSV se solicita al ViewModel, que deja el contenido en
 * [ResultHistoryState.exportCsv]. Aquí se envuelve en un [ShareFile] y se
 * comparte como archivo adjunto, no como texto pegado.
 *
 * @param clientId Si es null, muestra los resultados del usuario actual.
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
    val shareFile = rememberFileShareLauncher()

    // Infinite scroll trigger
    val shouldLoadMore by remember {
        derivedStateOf {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            lastVisible >= state.displayedResults.size - 3 &&
                state.hasMorePages &&
                !state.isLoading &&
                !state.isLoadingMore
        }
    }
    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) viewModel.onEvent(ResultHistoryEvent.LoadMore)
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
            viewModel.onEvent(ResultHistoryEvent.ShareConsumed)
        }
    }

    // Chips de prueba: salen de la consulta ligera, no de la página visible.
    val testIds = state.testIds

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
                        onClick = { viewModel.onEvent(ResultHistoryEvent.ExportRequested) },
                        enabled = state.displayedResults.isNotEmpty() && !state.isExporting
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
                                contentDescription = "Exportar historial de resultados en CSV"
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
            // Test filter chips (only if multiple tests present)
            if (testIds.size > 1) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = state.selectedTestId == null,
                                onClick = { viewModel.onEvent(ResultHistoryEvent.FilterByTest(null)) },
                                label = { Text("Todas") }
                            )
                        }
                        items(testIds.size) { index ->
                            val testId = testIds[index]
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
                    text = "${state.totalCount ?: state.displayedResults.size} resultados",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
            }

            // Error al cargar otra página o al exportar, sin ocultar lo ya cargado
            val inlineError = state.error
            if (inlineError != null && state.displayedResults.isNotEmpty()) {
                item {
                    Text(
                        text = inlineError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }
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
                            testName = state.testNames[result.physicalTestId],
                            onComment = {
                                viewModel.onEvent(ResultHistoryEvent.OpenComments(result.id))
                            }
                        )
                    }
                }
            }

            // Indicador de página siguiente (no confundir con la carga inicial)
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

    // P-06 · hoja de comentarios de una marca. Se abre desde "Comentar" en la
    // tarjeta y comparte listado y formulario entre cliente y entrenador.
    val commentResultId = state.commentResultId
    if (commentResultId != null) {
        val result = state.displayedResults.firstOrNull { it.id == commentResultId }
        ResultCommentsSheet(
            state = state,
            testName = result?.let { state.testNames[it.physicalTestId] },
            resultDate = result?.let { formatResultDate(it.recordedDate) },
            onDismiss = { viewModel.onEvent(ResultHistoryEvent.CloseComments) },
            onTextChange = { viewModel.onEvent(ResultHistoryEvent.UpdateCommentText(it)) },
            onSend = { viewModel.onEvent(ResultHistoryEvent.SendComment) },
            onRetry = { viewModel.onEvent(ResultHistoryEvent.RetryComments) }
        )
    }
}

/**
 * P-06 · hoja inferior con los comentarios de una marca y su campo de alta.
 *
 * Cubre carga, vacío, error con reintento y contenido. El scroll del contenido
 * deja sitio al teclado para que el campo de comentario no quede tapado.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ResultCommentsSheet(
    state: ResultHistoryState,
    testName: String?,
    resultDate: String?,
    onDismiss: () -> Unit,
    onTextChange: (String) -> Unit,
    onSend: () -> Unit,
    onRetry: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = Spacing.lg)
                .padding(bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm)
        ) {
            Text(
                text = "Comentarios",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = listOfNotNull(testName, resultDate).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = Spacing.sm))

            when {
                state.isLoadingComments && state.comments.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(Spacing.xl),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }

                state.commentsError != null && state.comments.isEmpty() -> {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(Spacing.sm)
                    ) {
                        Text(
                            text = state.commentsError,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                        TextButton(onClick = onRetry) { Text("Reintentar") }
                    }
                }

                state.comments.isEmpty() -> {
                    Text(
                        text = "Aún no hay comentarios en esta marca. Sé el primero en comentarla.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                else -> {
                    state.comments.forEachIndexed { index, comment ->
                        CommentItem(comment = comment)
                        if (index < state.comments.lastIndex) HorizontalDivider()
                    }
                    // Un fallo al enviar se muestra sin ocultar los comentarios.
                    state.commentError?.let { message ->
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = Spacing.sm))

            CommentComposer(
                text = state.commentText,
                onTextChange = onTextChange,
                onSend = onSend,
                isSending = state.isSendingComment,
                error = state.commentError,
                placeholder = "Comenta esta marca con tu entrenador…"
            )
        }
    }
}

@Composable
private fun ResultCard(
    result: TestResult,
    testName: String? = null,
    onComment: () -> Unit
) {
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

            // P-06 · comentarios anclados a esta marca
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onComment) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Comment,
                        contentDescription = null,
                        modifier = Modifier.size(Sizes.iconSmall)
                    )
                    Spacer(modifier = Modifier.width(Spacing.sm))
                    Text("Comentar")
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
