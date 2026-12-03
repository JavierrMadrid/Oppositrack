package com.oppositrack.core.platform

import android.util.Log
import com.google.firebase.messaging.FirebaseMessaging
import com.oppositrack.domain.model.PushPlatform
import com.oppositrack.domain.model.PushTokenInfo
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

actual fun createPushTokenProvider(): PushTokenProvider = FirebasePushTokenProvider()

private class FirebasePushTokenProvider : PushTokenProvider {

    override suspend fun getToken(): PushTokenInfo? {
        return try {
            suspendCancellableCoroutine { continuation ->
                FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
                    if (!continuation.isActive) return@addOnCompleteListener

                    if (task.isSuccessful) {
                        val token = task.result?.takeIf { it.isNotBlank() }
                        continuation.resume(
                            token?.let { PushTokenInfo(it, PushPlatform.ANDROID) }
                        )
                    } else {
                        Log.w(TAG, "No se pudo obtener el token FCM", task.exception)
                        continuation.resume(null)
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Firebase Messaging no está disponible", e)
            null
        }
    }

    private companion object {
        const val TAG = "PushTokenProvider"
    }
}
