package com.oppositrack.presentation.note

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.oppositrack.presentation.theme.ButtonShape
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** Preset colors for notes — all work well with white text. */
private val NOTE_COLORS = listOf(
    "#E53935",  // Red
    "#FF9800",  // Orange
    "#00897B",  // Teal
    "#43A047",  // Green
    "#1E88E5",  // Blue
    "#8E24AA",  // Purple
    "#546E7A",  // Blue-grey
    "#795548"   // Brown
)

/**
 * Screen to create a NOTE-type training entry.
 *
 * Allows the user to:
 * - Type a short note text
 * - Pick one of 8 preset colors
 * - Save the note (creates a NOTE Training on the given date)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateNoteScreen(
    selectedDate: String?,
    onNavigateBack: () -> Unit,
    onNoteSaved: () -> Unit
) {
    val viewModel = koinViewModel<CreateNoteViewModel> { parametersOf(selectedDate) }
    val state by viewModel.state.collectAsStateWithLifecycle()

    // Navigate back once note is saved
    LaunchedEffect(state.noteSaved) {
        if (state.noteSaved) onNoteSaved()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Nueva Nota") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver")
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            // Note text field — rectangular (4dp corners)
            OutlinedTextField(
                value = state.text,
                onValueChange = { viewModel.onEvent(CreateNoteEvent.SetText(it)) },
                label = { Text("Texto de la nota") },
                placeholder = { Text("Escribe tu nota aquí...") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 3,
                maxLines = 6,
                shape = androidx.compose.foundation.shape.RoundedCornerShape(4.dp)
            )

            // Color picker
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Color de la nota",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    NOTE_COLORS.forEach { hex ->
                        ColorCircle(
                            hex = hex,
                            isSelected = state.selectedColor == hex,
                            onClick = { viewModel.onEvent(CreateNoteEvent.SelectColor(hex)) }
                        )
                    }
                }
            }

            // Error message
            if (state.error != null) {
                Text(
                    text = state.error!!,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            // Save button
            Button(
                onClick = { viewModel.onEvent(CreateNoteEvent.Save) },
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.isLoading && state.text.isNotBlank(),
                shape = ButtonShape
            ) {
                if (state.isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Text("Guardar nota")
                }
            }
        }

        // Full-screen overlay while saving
        if (state.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        }
        } // end outer Box
    }
}

@Composable
private fun ColorCircle(
    hex: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val color = hex.parseHexColor() ?: Color.Gray

    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(color)
            .border(
                width = if (isSelected) 3.dp else 0.dp,
                color = MaterialTheme.colorScheme.onSurface,
                shape = CircleShape
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (isSelected) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

private fun String.parseHexColor(): Color? = try {
    val clean = removePrefix("#")
    if (clean.length == 6) {
        val r = clean.substring(0, 2).toInt(16)
        val g = clean.substring(2, 4).toInt(16)
        val b = clean.substring(4, 6).toInt(16)
        Color(r / 255f, g / 255f, b / 255f)
    } else null
} catch (_: Exception) {
    null
}
