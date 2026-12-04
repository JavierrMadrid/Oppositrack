package com.oppositrack.presentation.util

import androidx.compose.runtime.Composable

/**
 * Abre una URL en el reproductor o visor del sistema (P-17).
 *
 * Se usa para vídeos, imágenes y PDF: la app no implementa un reproductor de
 * vídeo ni un visor de documentos en v1. [onError] recibe un mensaje en
 * español si no hay ninguna app capaz de abrir el enlace.
 */
@Composable
expect fun rememberUrlOpener(onError: (String) -> Unit): (String) -> Unit
