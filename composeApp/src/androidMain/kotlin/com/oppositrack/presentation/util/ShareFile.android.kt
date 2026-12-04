package com.oppositrack.presentation.util

import android.content.ClipData
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import java.io.File

/**
 * Comparte un archivo como adjunto con `ACTION_SEND`.
 *
 * El archivo se escribe en `cacheDir/exports` y se expone mediante el
 * FileProvider declarado en el manifiesto de la app
 * (`${applicationId}.fileprovider`). Antes de escribir se limpian las
 * exportaciones anteriores para que la caché no crezca sin control.
 */
@Composable
actual fun rememberFileShareLauncher(): (ShareFile) -> Unit {
    val context = LocalContext.current

    return { file ->
        val directory = File(context.cacheDir, "exports").apply { mkdirs() }
        directory.listFiles()?.forEach { previous -> previous.delete() }

        val target = File(directory, sanitizeShareFileName(file.name))
        target.writeBytes(file.bytes)

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            target
        )

        val send = Intent(Intent.ACTION_SEND).apply {
            type = file.mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TITLE, file.name)
            clipData = ClipData.newRawUri(file.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        val chooser = Intent.createChooser(send, "Compartir").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(chooser)
    }
}
