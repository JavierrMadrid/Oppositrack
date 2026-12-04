package com.oppositrack.presentation.settings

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
import com.oppositrack.core.widget.TrainingReminderSettings
import com.oppositrack.presentation.theme.OpposiTrackTheme

/**
 * P-20 · previews de la sección de recordatorios en Ajustes. Permiten revisar
 * claro/oscuro y los estados activado/desactivado sin arrancar la app.
 */
@Composable
private fun ReminderPreviewFrame(
    darkTheme: Boolean,
    settings: TrainingReminderSettings
) {
    OpposiTrackTheme(darkTheme = darkTheme) {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                TrainingReminderSection(
                    settings = settings,
                    onEnabledChange = {},
                    onChangeTime = {}
                )
            }
        }
    }
}

@Preview(name = "Recordatorio activado · claro", showBackground = true)
@Composable
private fun ReminderEnabledLightPreview() {
    ReminderPreviewFrame(
        darkTheme = false,
        settings = TrainingReminderSettings(enabled = true, hour = 19, minute = 0)
    )
}

@Preview(name = "Recordatorio desactivado · oscuro", showBackground = true)
@Composable
private fun ReminderDisabledDarkPreview() {
    ReminderPreviewFrame(
        darkTheme = true,
        settings = TrainingReminderSettings(enabled = false)
    )
}
