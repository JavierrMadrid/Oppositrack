package com.oppositrack.presentation.util

import androidx.compose.runtime.Composable

/**
 * Archivo elegido en el selector del sistema (P-17).
 *
 * Se transporta el contenido en memoria porque el caso de uso
 * [com.oppositrack.domain.usecase.training.AddSessionMediaUseCase] recibe el
 * `ByteArray` y hoy no hay un flujo de streaming en el contrato.
 */
class PickedMedia(
    val fileName: String,
    val mimeType: String,
    val fileData: ByteArray,
    val durationSeconds: Int? = null
)

/** Tipo de media que se quiere elegir en el selector del sistema. */
enum class MediaKind {
    AUDIO,
    VIDEO
}

/**
 * Selector de audio/vídeo del sistema.
 *
 * Devuelve un lambda que abre el selector filtrado por [MediaKind]. El archivo
 * se entrega ya leído en [onPicked]; cualquier fallo de lectura o de tamaño se
 * comunica por [onError] con un mensaje en español listo para mostrar.
 *
 * En Android se usa Storage Access Framework (no requiere permisos). En iOS,
 * `UIDocumentPickerViewController` en modo importación.
 */
@Composable
expect fun rememberMediaPickerLauncher(
    onPicked: (PickedMedia) -> Unit,
    onError: (String) -> Unit
): (MediaKind) -> Unit

/** Tamaño máximo aceptado por el backend (25 MB). */
const val MAX_MEDIA_BYTES: Long = 25L * 1024 * 1024
