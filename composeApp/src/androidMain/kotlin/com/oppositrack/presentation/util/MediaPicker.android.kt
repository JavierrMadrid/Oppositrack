package com.oppositrack.presentation.util

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import java.io.ByteArrayOutputStream
import java.io.InputStream
import kotlin.math.roundToInt

@Composable
actual fun rememberMediaPickerLauncher(
    onPicked: (PickedMedia) -> Unit,
    onError: (String) -> Unit
): (MediaKind) -> Unit {
    val context = LocalContext.current

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            readPickedMedia(context, uri, onPicked, onError)
        }
    }

    return remember(launcher) {
        { kind ->
            launcher.launch(if (kind == MediaKind.AUDIO) "audio/*" else "video/*")
        }
    }
}

private class MediaTooLargeException : Exception()

/**
 * Lee nombre, MIME, bytes y duración del `content://` elegido.
 *
 * Se valida el tamaño antes de copiar cuando el proveedor lo expone y, en
 * cualquier caso, la lectura está acotada a [MAX_MEDIA_BYTES] para no cargar
 * en memoria un archivo enorme.
 */
private fun readPickedMedia(
    context: Context,
    uri: Uri,
    onPicked: (PickedMedia) -> Unit,
    onError: (String) -> Unit
) {
    try {
        val resolver = context.contentResolver
        val name = queryString(context, uri, OpenableColumns.DISPLAY_NAME)
            ?: uri.lastPathSegment
            ?: "adjunto"

        val declaredSize = queryLong(context, uri, OpenableColumns.SIZE)
        if (declaredSize != null && declaredSize > MAX_MEDIA_BYTES) {
            onError("El archivo no puede superar los 25 MB")
            return
        }

        val bytes = resolver.openInputStream(uri)?.use { readBounded(it) }
        if (bytes == null) {
            onError("No se pudo leer el archivo")
            return
        }

        val mimeType = resolver.getType(uri)
            ?.substringBefore(';')
            ?.trim()
            ?.takeIf { it.isNotBlank() && it != "application/octet-stream" }
            ?: mimeFromFileName(name)

        onPicked(
            PickedMedia(
                fileName = name,
                mimeType = mimeType,
                fileData = bytes,
                durationSeconds = readDurationSeconds(context, uri)
            )
        )
    } catch (_: MediaTooLargeException) {
        onError("El archivo no puede superar los 25 MB")
    } catch (_: Exception) {
        onError("No se pudo leer el archivo. Inténtalo de nuevo.")
    }
}

private fun readBounded(input: InputStream): ByteArray {
    val output = ByteArrayOutputStream()
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    var total = 0L
    while (true) {
        val read = input.read(buffer)
        if (read < 0) break
        total += read
        if (total > MAX_MEDIA_BYTES) throw MediaTooLargeException()
        output.write(buffer, 0, read)
    }
    return output.toByteArray()
}

private fun queryString(context: Context, uri: Uri, column: String): String? {
    return runCatching {
        context.contentResolver.query(uri, arrayOf(column), null, null, null)?.use { cursor ->
            if (!cursor.moveToFirst()) return@use null
            val index = cursor.getColumnIndex(column)
            if (index >= 0) cursor.getString(index) else null
        }
    }.getOrNull()
}

private fun queryLong(context: Context, uri: Uri, column: String): Long? {
    return runCatching {
        context.contentResolver.query(uri, arrayOf(column), null, null, null)?.use { cursor ->
            if (!cursor.moveToFirst()) return@use null
            val index = cursor.getColumnIndex(column)
            if (index >= 0 && !cursor.isNull(index)) cursor.getLong(index) else null
        }
    }.getOrNull()?.takeIf { it >= 0 }
}

/** Duración en segundos redondeados; null si el proveedor no la expone. */
private fun readDurationSeconds(context: Context, uri: Uri): Int? {
    val retriever = MediaMetadataRetriever()
    return try {
        val descriptor = context.contentResolver.openFileDescriptor(uri, "r") ?: return null
        descriptor.use { retriever.setDataSource(it.fileDescriptor) }
        val millis = retriever
            .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            ?.toLongOrNull()
            ?: return null
        if (millis <= 0L) null else (millis / 1000.0).roundToInt()
    } catch (_: Exception) {
        null
    } finally {
        runCatching { retriever.release() }
    }
}

private fun mimeFromFileName(fileName: String): String {
    return when (fileName.substringAfterLast('.', "").lowercase()) {
        "m4a", "mp4a" -> "audio/mp4"
        "mp3" -> "audio/mpeg"
        "wav" -> "audio/wav"
        "aac" -> "audio/aac"
        "ogg", "opus" -> "audio/ogg"
        "caf" -> "audio/x-caf"
        "mov" -> "video/quicktime"
        "m4v" -> "video/x-m4v"
        "webm" -> "video/webm"
        "3gp" -> "video/3gpp"
        else -> "video/mp4"
    }
}
