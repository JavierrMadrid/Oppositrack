package com.oppositrack.presentation.trainer.groupdetail

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.oppositrack.presentation.theme.OpposiTrackTheme
import kotlinx.datetime.LocalDate

/**
 * P-12 · preview de la tarjeta "Duplicar la semana anterior" del detalle del
 * grupo, en claro y oscuro.
 */
@Composable
private fun PreviewCard(darkTheme: Boolean) {
    OpposiTrackTheme(darkTheme = darkTheme) {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                DuplicateWeekCard(
                    previousWeekStart = LocalDate(2026, 11, 30),
                    currentWeekStart = LocalDate(2026, 12, 7),
                    isDuplicating = false,
                    enabled = true,
                    onDuplicate = {}
                )
            }
        }
    }
}

@Preview(name = "Duplicar semana · claro", showBackground = true, heightDp = 320)
@Composable
private fun DuplicateWeekLightPreview() {
    PreviewCard(darkTheme = false)
}

@Preview(name = "Duplicar semana · oscuro", showBackground = true, heightDp = 320)
@Composable
private fun DuplicateWeekDarkPreview() {
    PreviewCard(darkTheme = true)
}
