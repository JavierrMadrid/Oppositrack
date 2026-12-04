package com.oppositrack.presentation.util

import androidx.compose.runtime.Composable
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.Foundation.NSData
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.dataWithBytes
import platform.Foundation.writeToFile
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIApplication

/**
 * Comparte un archivo como adjunto en iOS.
 *
 * Se escribe en `NSTemporaryDirectory()` y se pasa una `NSURL` a
 * `UIActivityViewController`, que muestra la hoja de compartir del sistema.
 */
@OptIn(ExperimentalForeignApi::class)
@Composable
actual fun rememberFileShareLauncher(): (ShareFile) -> Unit {
    return { file ->
        val path = NSTemporaryDirectory() + sanitizeShareFileName(file.name)
        val data = if (file.bytes.isEmpty()) {
            NSData.dataWithBytes(null, 0u)
        } else {
            file.bytes.usePinned { pinned ->
                NSData.dataWithBytes(
                    bytes = pinned.addressOf(0),
                    length = file.bytes.size.toULong()
                )
            }
        }
        data.writeToFile(path, atomically = true)

        val url = NSURL.fileURLWithPath(path)
        val controller = UIActivityViewController(
            activityItems = listOf(url),
            applicationActivities = null
        )
        UIApplication.sharedApplication.keyWindow?.rootViewController
            ?.presentViewController(controller, animated = true, completion = null)
    }
}
