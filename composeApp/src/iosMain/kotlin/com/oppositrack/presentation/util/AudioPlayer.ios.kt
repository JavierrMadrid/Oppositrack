package com.oppositrack.presentation.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.cinterop.ExperimentalForeignApi
import platform.AVFoundation.AVPlayer
import platform.AVFoundation.AVPlayerItem
import platform.AVFoundation.AVPlayerItemDidPlayToEndTimeNotification
import platform.AVFoundation.AVPlayerItemFailedToPlayToEndTimeNotification
import platform.AVFoundation.pause
import platform.AVFoundation.play
import platform.AVFoundation.replaceCurrentItemWithPlayerItem
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.Foundation.NSURL
import platform.darwin.NSObjectProtocol

/**
 * Reproductor de audio con `AVPlayer` (API del sistema, sin dependencias).
 * Mantiene la referencia al observador de fin de reproducción y la elimina al
 * cambiar de pista o al salir de la composición.
 */
@OptIn(ExperimentalForeignApi::class)
@Composable
actual fun rememberAudioPlayer(
    onCompleted: () -> Unit,
    onError: (String) -> Unit
): AudioPlayer {
    val currentOnCompleted = rememberUpdatedState(onCompleted)
    val currentOnError = rememberUpdatedState(onError)

    val player = remember {
        object : AudioPlayer {
            private val avPlayer = AVPlayer()
            private val observers = mutableListOf<NSObjectProtocol>()

            override fun play(url: String) {
                stop()
                val nsUrl = NSURL.URLWithString(url)
                if (nsUrl == null) {
                    currentOnError.value("El enlace del audio no es válido")
                    return
                }

                val item = AVPlayerItem(uRL = nsUrl)
                avPlayer.replaceCurrentItemWithPlayerItem(item)

                observers += NSNotificationCenter.defaultCenter.addObserverForName(
                    name = AVPlayerItemDidPlayToEndTimeNotification,
                    `object` = item,
                    queue = NSOperationQueue.mainQueue,
                    usingBlock = { currentOnCompleted.value() }
                )
                observers += NSNotificationCenter.defaultCenter.addObserverForName(
                    name = AVPlayerItemFailedToPlayToEndTimeNotification,
                    `object` = item,
                    queue = NSOperationQueue.mainQueue,
                    usingBlock = { currentOnError.value("No se pudo reproducir el audio") }
                )

                avPlayer.play()
            }

            override fun stop() {
                observers.forEach { NSNotificationCenter.defaultCenter.removeObserver(it) }
                observers.clear()
                avPlayer.pause()
                avPlayer.replaceCurrentItemWithPlayerItem(null)
            }
        }
    }

    DisposableEffect(player) {
        onDispose { player.stop() }
    }

    return player
}
