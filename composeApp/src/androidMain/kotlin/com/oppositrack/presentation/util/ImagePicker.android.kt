package com.oppositrack.presentation.util

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

@Composable
actual fun rememberImagePickerLauncher(onImagePicked: (ByteArray) -> Unit): () -> Unit {
    val context = LocalContext.current

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let { selectedUri ->
            try {
                val bytes = context.contentResolver.openInputStream(selectedUri)?.use { stream ->
                    stream.readBytes()
                }
                if (bytes != null) {
                    onImagePicked(bytes)
                }
            } catch (_: Exception) {
                // Silently ignore pick errors
            }
        }
    }

    return { launcher.launch("image/*") }
}
