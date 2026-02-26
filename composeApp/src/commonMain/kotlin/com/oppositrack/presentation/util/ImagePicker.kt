package com.oppositrack.presentation.util

import androidx.compose.runtime.Composable

/**
 * Cross-platform image picker launcher.
 * Returns a lambda that when invoked opens the platform image picker.
 * The picked image is returned as a ByteArray via [onImagePicked].
 */
@Composable
expect fun rememberImagePickerLauncher(onImagePicked: (ByteArray) -> Unit): () -> Unit
