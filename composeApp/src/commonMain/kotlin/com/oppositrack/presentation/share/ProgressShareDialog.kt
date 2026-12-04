package com.oppositrack.presentation.share

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.oppositrack.presentation.theme.ButtonShape
import com.oppositrack.presentation.theme.Sizes
import com.oppositrack.presentation.theme.Spacing
import com.oppositrack.presentation.util.ShareFile
import com.oppositrack.presentation.util.rememberFileShareLauncher
import kotlinx.coroutines.launch

/** Acciones del diálogo de compartir, para bloquear botones mientras trabajan. */
private enum class ShareAction { IMAGE, PDF }

/**
 * Diálogo de vista previa y compartición del progreso (P-22).
 *
 * La tarjeta se compone tal cual se verá en la imagen y se captura con
 * [rememberGraphicsLayer]: al pulsar «Compartir imagen» se rasteriza la capa a
 * un [androidx.compose.ui.graphics.ImageBitmap], se codifica a PNG y se abre la
 * hoja de compartir con el archivo adjunto.
 *
 * El informe PDF se genera al vuelo desde [reportData] y se comparte con MIME
 * `application/pdf`. Ninguna de las dos acciones incluye datos personales.
 */
@Composable
fun ProgressShareDialog(
    data: ProgressShareData,
    reportData: ProgressReportData,
    onDismiss: () -> Unit
) {
    val graphicsLayer = rememberGraphicsLayer()
    val shareFile = rememberFileShareLauncher()
    val scope = rememberCoroutineScope()

    var busyAction by remember { mutableStateOf<ShareAction?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val fileDate = remember(data.generatedAt) { localDateOf(data.generatedAt) }

    fun shareImage() {
        if (busyAction != null) return
        error = null
        busyAction = ShareAction.IMAGE
        scope.launch {
            try {
                val bitmap = graphicsLayer.toImageBitmap()
                val bytes = bitmap.encodeToPng()
                shareFile(
                    ShareFile(
                        name = progressImageFileName(fileDate),
                        mimeType = "image/png",
                        bytes = bytes
                    )
                )
                onDismiss()
            } catch (exception: Exception) {
                error = "No se pudo generar la imagen. Inténtalo de nuevo."
            } finally {
                busyAction = null
            }
        }
    }

    fun sharePdf() {
        if (busyAction != null) return
        error = null
        busyAction = ShareAction.PDF
        scope.launch {
            try {
                val bytes = buildProgressReportPdf(reportData)
                shareFile(
                    ShareFile(
                        name = progressReportFileName(fileDate),
                        mimeType = "application/pdf",
                        bytes = bytes
                    )
                )
                onDismiss()
            } catch (exception: Exception) {
                error = "No se pudo generar el informe. Inténtalo de nuevo."
            } finally {
                busyAction = null
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 460.dp),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(Spacing.xl),
                verticalArrangement = Arrangement.spacedBy(Spacing.lg)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Text(
                        text = "Compartir progreso",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Así se verá la tarjeta que compartas. Solo incluye tus marcas deportivas.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .drawWithContent {
                            graphicsLayer.record {
                                this@drawWithContent.drawContent()
                            }
                            drawLayer(graphicsLayer)
                        }
                ) {
                    ProgressShareCard(data = data)
                }

                error?.let { message ->
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    Button(
                        onClick = { shareImage() },
                        enabled = busyAction == null,
                        modifier = Modifier.fillMaxWidth().height(Sizes.buttonMinHeight),
                        shape = ButtonShape
                    ) {
                        ShareButtonContent(
                            label = if (busyAction == ShareAction.IMAGE) {
                                "Preparando la imagen…"
                            } else {
                                "Compartir imagen"
                            },
                            loading = busyAction == ShareAction.IMAGE,
                            indicatorColor = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                    OutlinedButton(
                        onClick = { sharePdf() },
                        enabled = busyAction == null,
                        modifier = Modifier.fillMaxWidth().height(Sizes.buttonMinHeight),
                        shape = ButtonShape
                    ) {
                        ShareButtonContent(
                            label = if (busyAction == ShareAction.PDF) {
                                "Preparando el informe…"
                            } else {
                                "Informe PDF"
                            },
                            loading = busyAction == ShareAction.PDF,
                            indicatorColor = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onDismiss,
                        enabled = busyAction == null
                    ) {
                        Text("Cerrar")
                    }
                }
            }
        }
    }
}

@Composable
private fun ShareButtonContent(
    label: String,
    loading: Boolean,
    indicatorColor: Color
) {
    if (loading) {
        CircularProgressIndicator(
            modifier = Modifier.size(Sizes.iconSmall),
            strokeWidth = 2.dp,
            color = indicatorColor
        )
        Text(
            text = label,
            modifier = Modifier.padding(start = Spacing.sm)
        )
    } else {
        Text(label)
    }
}
