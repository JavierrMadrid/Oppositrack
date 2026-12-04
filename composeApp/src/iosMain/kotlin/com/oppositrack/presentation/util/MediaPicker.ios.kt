package com.oppositrack.presentation.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.AVFoundation.AVURLAsset
import platform.CoreMedia.CMTimeGetSeconds
import platform.Foundation.NSData
import platform.Foundation.dataWithContentsOfURL
import platform.Foundation.NSURL
import platform.UIKit.UIApplication
import platform.UIKit.UIDocumentPickerDelegateProtocol
import platform.UIKit.UIDocumentPickerMode
import platform.UIKit.UIDocumentPickerViewController
import platform.darwin.NSObject
import platform.posix.memcpy
import kotlin.math.roundToInt

@OptIn(ExperimentalForeignApi::class)
@Composable
actual fun rememberMediaPickerLauncher(
    onPicked: (PickedMedia) -> Unit,
    onError: (String) -> Unit
): (MediaKind) -> Unit {
    val delegate = remember {
        MediaPickerDelegate(
            onPicked = { onPicked(it) },
            onError = { onError(it) }
        )
    }

    return remember(delegate) {
        { kind ->
            delegate.prepare(kind)
            val picker = UIDocumentPickerViewController(
                documentTypes = listOf(
                    if (kind == MediaKind.AUDIO) "public.audio" else "public.movie"
                ),
                inMode = UIDocumentPickerMode.UIDocumentPickerModeImport
            )
            picker.delegate = delegate
            picker.allowsMultipleSelection = false
            UIApplication.sharedApplication.keyWindow?.rootViewController
                ?.presentViewController(picker, animated = true, completion = null)
        }
    }
}

/**
 * Delegado del selector de documentos.
 *
 * En modo importación iOS puede contestar por el callback moderno
 * (`didPickDocumentsAtURLs`) o por el antiguo (`didPickDocumentAtURL`); se
 * implementan ambos y un flag evita procesar dos veces el mismo archivo.
 */
@OptIn(ExperimentalForeignApi::class)
private class MediaPickerDelegate(
    var onPicked: (PickedMedia) -> Unit,
    var onError: (String) -> Unit
) : NSObject(), UIDocumentPickerDelegateProtocol {

    private var kind: MediaKind = MediaKind.AUDIO
    private var consumed = false

    fun prepare(kind: MediaKind) {
        this.kind = kind
        this.consumed = false
    }

    override fun documentPicker(
        controller: UIDocumentPickerViewController,
        didPickDocumentsAtURLs: List<*>
    ) {
        controller.dismissViewControllerAnimated(true, null)
        val url = didPickDocumentsAtURLs.firstOrNull() as? NSURL ?: return
        handle(url)
    }

    @Suppress("DEPRECATION")
    override fun documentPicker(
        controller: UIDocumentPickerViewController,
        didPickDocumentAtURL: NSURL
    ) {
        controller.dismissViewControllerAnimated(true, null)
        handle(didPickDocumentAtURL)
    }

    override fun documentPickerWasCancelled(controller: UIDocumentPickerViewController) {
        controller.dismissViewControllerAnimated(true, null)
    }

    @OptIn(ExperimentalForeignApi::class)
    private fun handle(url: NSURL) {
        if (consumed) return
        consumed = true

        val hasAccess = url.startAccessingSecurityScopedResource()
        try {
            val name = url.lastPathComponent ?: "adjunto"
            val data = NSData.dataWithContentsOfURL(url)
            if (data == null) {
                onError("No se pudo leer el archivo")
                return
            }
            if (data.length.toLong() > MAX_MEDIA_BYTES) {
                onError("El archivo no puede superar los 25 MB")
                return
            }

            val bytes = ByteArray(data.length.toInt())
            bytes.usePinned { pinned ->
                memcpy(pinned.addressOf(0), data.bytes, data.length)
            }

            onPicked(
                PickedMedia(
                    fileName = name,
                    mimeType = mimeFromFileName(name, kind),
                    fileData = bytes,
                    durationSeconds = readDurationSeconds(url)
                )
            )
        } catch (_: Throwable) {
            onError("No se pudo leer el archivo. Inténtalo de nuevo.")
        } finally {
            if (hasAccess) url.stopAccessingSecurityScopedResource()
        }
    }
}

@OptIn(ExperimentalForeignApi::class)
private fun readDurationSeconds(url: NSURL): Int? {
    return try {
        val asset = AVURLAsset(uRL = url, options = null)
        val seconds = CMTimeGetSeconds(asset.duration)
        if (seconds.isNaN() || seconds <= 0.0) null else seconds.roundToInt()
    } catch (_: Throwable) {
        null
    }
}

private fun mimeFromFileName(fileName: String, kind: MediaKind): String {
    return when (fileName.substringAfterLast('.', "").lowercase()) {
        "m4a", "mp4a" -> "audio/mp4"
        "mp3" -> "audio/mpeg"
        "wav", "wave" -> "audio/wav"
        "aac" -> "audio/aac"
        "caf" -> "audio/x-caf"
        "aiff", "aif" -> "audio/aiff"
        "ogg", "opus" -> "audio/ogg"
        "mov" -> "video/quicktime"
        "m4v" -> "video/x-m4v"
        "webm" -> "video/webm"
        "3gp" -> "video/3gpp"
        "mp4" -> "video/mp4"
        else -> if (kind == MediaKind.AUDIO) "audio/mp4" else "video/mp4"
    }
}
