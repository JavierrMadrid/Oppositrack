package com.oppositrack.presentation.share

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.oppositrack.domain.model.ProgressTrend
import com.oppositrack.presentation.theme.OpposiTrackTheme
import kotlin.time.Instant

/**
 * P-22 · previews de la tarjeta de progreso para revisar claro/oscuro sin
 * arrancar la app. Solo Android: ui-tooling-preview vive en androidMain.
 */
@Preview(name = "Tarjeta de progreso · claro", showBackground = true, widthDp = 380)
@Composable
private fun ProgressShareCardLightPreview() {
    OpposiTrackTheme(darkTheme = false) {
        PreviewBackground { ProgressShareCard(data = previewShareData()) }
    }
}

@Preview(name = "Tarjeta de progreso · oscuro", showBackground = true, widthDp = 380)
@Composable
private fun ProgressShareCardDarkPreview() {
    OpposiTrackTheme(darkTheme = true) {
        PreviewBackground { ProgressShareCard(data = previewShareData()) }
    }
}

@Preview(name = "Tarjeta de progreso · sin marcas", showBackground = true, widthDp = 380)
@Composable
private fun ProgressShareCardEmptyPreview() {
    OpposiTrackTheme(darkTheme = false) {
        PreviewBackground {
            ProgressShareCard(
                data = previewShareData().copy(
                    testsWithData = 0,
                    totalResults = 0,
                    passRatePercent = 0,
                    improvingCount = 0,
                    stableCount = 0,
                    decliningCount = 0,
                    bestTests = emptyList()
                )
            )
        }
    }
}

@Composable
private fun PreviewBackground(content: @Composable () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.background) {
        androidx.compose.foundation.layout.Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background)
                .padding(16.dp)
        ) {
            content()
        }
    }
}

private fun previewShareData() = ProgressShareData(
    title = "Guardia Civil",
    testsWithData = 4,
    totalResults = 18,
    passRatePercent = 72,
    improvingCount = 2,
    stableCount = 1,
    decliningCount = 1,
    bestTests = listOf(
        ProgressShareTest("Salto vertical", "62 cm", ProgressTrend.IMPROVING),
        ProgressShareTest("Plancha abdominal", "1:45", ProgressTrend.STABLE),
        ProgressShareTest("Sprint 50 m", "8,2 s", ProgressTrend.DECLINING)
    ),
    generatedOn = "04/12/2026",
    generatedAt = Instant.parse("2026-12-04T10:30:00Z")
)
