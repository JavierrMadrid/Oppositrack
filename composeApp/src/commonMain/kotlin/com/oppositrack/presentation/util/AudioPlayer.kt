package com.oppositrack.presentation.util

import androidx.compose.runtime.Composable

/**
 * Reproductor de audio mínimo de la app (P-17).
 *
 * El estado de "qué se está reproduciendo" vive en el ViewModel; esta interfaz
 * solo ejecuta la orden sobre el reproductor de plataforma.
 */
interface AudioPlayer {
    /** Empieza a reproducir [url] (normalmente una URL firmada temporal). */
    fun play(url: String)

    /** Detiene la reproducción y libera el ítem actual. */
    fun stop()
}

/**
 * Crea un reproductor de audio ligado al ciclo de vida de la composición.
 *
 * Usa `MediaPlayer` en Android y `AVPlayer` en iOS: APIs del sistema, sin
 * dependencias nuevas. [onCompleted] se invoca al terminar; [onError] cuando
 * el archivo no se puede abrir o reproducir.
 */
@Composable
expect fun rememberAudioPlayer(
    onCompleted: () -> Unit,
    onError: (String) -> Unit
): AudioPlayer
