package com.oppositrack.presentation.util

import androidx.compose.runtime.Composable

/**
 * Archivo listo para compartir (P-22).
 *
 * Se usa para adjuntar el PNG de la tarjeta de progreso, el informe PDF y los
 * CSV de los historiales, en lugar de pegar su contenido como texto.
 *
 * @property name nombre visible del archivo, con extensión.
 * @property mimeType tipo MIME que espera la hoja de compartir
 *   (`image/png`, `application/pdf` o `text/csv`).
 * @property bytes contenido completo del archivo.
 */
class ShareFile(
    val name: String,
    val mimeType: String,
    val bytes: ByteArray
)

/**
 * Devuelve una función que abre la hoja nativa de compartir con el archivo
 * adjunto.
 *
 * Android: escribe en `cacheDir/exports` y comparte una URI de FileProvider.
 * iOS: escribe en `NSTemporaryDirectory()` y comparte una `NSURL`.
 */
@Composable
expect fun rememberFileShareLauncher(): (ShareFile) -> Unit

/**
 * Limpia el nombre de archivo para que no pueda escapar del directorio de
 * exportación: sin separadores de ruta y sin `..`.
 */
fun sanitizeShareFileName(name: String): String {
    val cleaned = name
        .replace('\\', '_')
        .replace('/', '_')
        .replace("..", "_")
        .trim()
    return cleaned.ifBlank { "oppositrack" }
}
