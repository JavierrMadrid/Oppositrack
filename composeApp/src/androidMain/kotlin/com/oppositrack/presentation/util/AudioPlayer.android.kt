package com.oppositrack.presentation.util

import android.media.AudioAttributes
import android.media.MediaPlayer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState

/**
 * Reproductor de audio con `MediaPlayer` (API del sistema, sin dependencias).
 * Las llamadas se hacen en el hilo principal, que es donde se invocan desde
 * la composición.
 */
@Composable
actual fun rememberAudioPlayer(
    onCompleted: () -> Unit,
    onError: (String) -> Unit
): AudioPlayer {
    val currentOnCompleted = rememberUpdatedState(onCompleted)
    val currentOnError = rememberUpdatedState(onError)
    val player = remember { MediaPlayer() }

    DisposableEffect(player) {
        onDispose {
            runCatching {
                player.setOnPreparedListener(null)
                player.setOnCompletionListener(null)
                player.setOnErrorListener(null)
                player.reset()
                player.release()
            }
        }
    }

    return remember(player) {
        object : AudioPlayer {
            override fun play(url: String) {
                try {
                    player.reset()
                    player.setAudioAttributes(
                        AudioAttributes.Builder()
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .build()
                    )
                    player.setDataSource(url)
                    player.setOnPreparedListener { it.start() }
                    player.setOnCompletionListener { currentOnCompleted.value() }
                    player.setOnErrorListener { _, _, _ ->
                        currentOnError.value("No se pudo reproducir el audio")
                        true
                    }
                    player.prepareAsync()
                } catch (_: Exception) {
                    currentOnError.value("No se pudo reproducir el audio")
                }
            }

            override fun stop() {
                runCatching {
                    player.setOnPreparedListener(null)
                    player.reset()
                }
            }
        }
    }
}
