package com.oppositrack.presentation.pinned

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.oppositrack.domain.model.PinnedMessage
import com.oppositrack.presentation.theme.OpposiTrackTheme
import kotlin.time.Clock

/**
 * P-08 · previews de las tarjetas del mensaje fijado para revisar claro/oscuro
 * sin arrancar la app. Solo Android: ui-tooling-preview vive en androidMain.
 */
private fun previewPinned(
    id: String,
    content: String,
    clientId: String? = null,
    groupId: String? = null
): PinnedMessage {
    val now = Clock.System.now()
    return PinnedMessage(
        id = id,
        trainerId = "trainer-1",
        clientId = clientId,
        groupId = groupId,
        content = content,
        createdAt = now,
        updatedAt = now,
        trainerName = "Laura Gómez"
    )
}

@Preview(name = "Fijado directo · claro", showBackground = true)
@Composable
private fun PinnedClientLightPreview() {
    OpposiTrackTheme(darkTheme = false) {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ClientPinnedMessagesSection(
                    directMessage = previewPinned(
                        id = "direct",
                        clientId = "client-1",
                        content = "Esta semana prioriza descansar y no fuerces el hombro."
                    ),
                    groupMessages = listOf(
                        previewPinned(
                            id = "group",
                            groupId = "group-1",
                            content = "El sábado hacemos simulacro completo a las 9:00."
                        )
                    )
                )
            }
        }
    }
}

@Preview(name = "Fijado directo · oscuro", showBackground = true)
@Composable
private fun PinnedClientDarkPreview() {
    OpposiTrackTheme(darkTheme = true) {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ClientPinnedMessagesSection(
                    directMessage = previewPinned(
                        id = "direct",
                        clientId = "client-1",
                        content = "Esta semana prioriza descansar y no fuerces el hombro."
                    ),
                    groupMessages = listOf(
                        previewPinned(
                            id = "group",
                            groupId = "group-1",
                            content = "El sábado hacemos simulacro completo a las 9:00."
                        )
                    )
                )
            }
        }
    }
}

@Preview(name = "Gestión entrenador · vacío", showBackground = true)
@Composable
private fun PinnedTrainerEmptyPreview() {
    OpposiTrackTheme(darkTheme = false) {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(modifier = Modifier.padding(16.dp)) {
                TrainerPinnedMessageCard(
                    message = null,
                    isLoading = false,
                    error = null,
                    actionError = null,
                    onRetry = {},
                    onPin = {},
                    onEdit = {},
                    onUnpin = {}
                )
            }
        }
    }
}
