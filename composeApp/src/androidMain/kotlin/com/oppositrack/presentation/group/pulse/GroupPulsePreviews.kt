package com.oppositrack.presentation.group.pulse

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
import com.oppositrack.domain.model.GroupChallenge
import com.oppositrack.domain.model.GroupChallengeProgress
import com.oppositrack.domain.model.GroupPulse
import com.oppositrack.domain.model.PinnedMessage
import com.oppositrack.presentation.theme.OpposiTrackTheme
import kotlin.time.Instant
import kotlinx.datetime.LocalDate

private val sampleChallenge = GroupChallenge(
    id = "challenge-1",
    groupId = "group-1",
    title = "30 entrenamientos en diciembre",
    description = "Cada miembro que complete una sesión suma para el grupo.",
    targetTrainings = 30,
    startDate = LocalDate(2026, 12, 1),
    endDate = LocalDate(2026, 12, 31),
    createdBy = "trainer-1",
    createdAt = Instant.parse("2026-12-01T09:00:00Z"),
    updatedAt = Instant.parse("2026-12-01T09:00:00Z")
)

private val samplePulse = GroupPulse(
    groupId = "group-1",
    groupName = "Oposición Policía Nacional",
    trainerName = "Marta Ruiz",
    memberCount = 8,
    trainingTodayCount = 5,
    completedTodayCount = 3,
    activeChallenge = GroupChallengeProgress(
        challenge = sampleChallenge,
        currentTrainings = 12
    ),
    pinnedMessage = PinnedMessage(
        id = "pinned-1",
        trainerId = "trainer-1",
        groupId = "group-1",
        content = "El sábado entrenamos a las 10:00 en el parque.",
        createdAt = Instant.parse("2026-12-02T09:00:00Z"),
        updatedAt = Instant.parse("2026-12-02T09:00:00Z"),
        trainerName = "Marta Ruiz"
    )
)

@Composable
private fun ClientPulsePreviewContent(darkTheme: Boolean) {
    OpposiTrackTheme(darkTheme = darkTheme) {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                ClientGroupPulseCard(pulse = samplePulse)
                ClientChallengeCard(progress = samplePulse.activeChallenge)
            }
        }
    }
}

@Preview(name = "Pulso del grupo · claro", showBackground = true, heightDp = 620)
@Composable
private fun ClientPulseLightPreview() {
    ClientPulsePreviewContent(darkTheme = false)
}

@Preview(name = "Pulso del grupo · oscuro", showBackground = true, heightDp = 620)
@Composable
private fun ClientPulseDarkPreview() {
    ClientPulsePreviewContent(darkTheme = true)
}

@Composable
private fun TrainerPulsePreviewContent(darkTheme: Boolean) {
    OpposiTrackTheme(darkTheme = darkTheme) {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                TrainerGroupPulseCard(
                    pulse = samplePulse,
                    isLoading = false,
                    error = null,
                    actionError = null,
                    isDeleting = false,
                    onRetry = {},
                    onCreateChallenge = {},
                    onDeleteChallenge = {}
                )
            }
        }
    }
}

@Preview(name = "Pulso del entrenador · claro", showBackground = true, heightDp = 560)
@Composable
private fun TrainerPulseLightPreview() {
    TrainerPulsePreviewContent(darkTheme = false)
}

@Preview(name = "Pulso del entrenador · oscuro", showBackground = true, heightDp = 560)
@Composable
private fun TrainerPulseDarkPreview() {
    TrainerPulsePreviewContent(darkTheme = true)
}
