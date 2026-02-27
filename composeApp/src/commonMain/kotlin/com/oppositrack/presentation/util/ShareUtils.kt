package com.oppositrack.presentation.util

import androidx.compose.runtime.Composable

/**
 * Returns a function that triggers the platform's native share sheet with the given text.
 * Android: uses Intent.ACTION_SEND
 * iOS: uses UIActivityViewController
 */
@Composable
expect fun rememberShareLauncher(): (String) -> Unit
