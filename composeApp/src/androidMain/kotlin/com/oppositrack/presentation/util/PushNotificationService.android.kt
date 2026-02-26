package com.oppositrack.presentation.util

import android.util.Log
import com.google.firebase.messaging.FirebaseMessaging
import com.oppositrack.domain.repository.UserRepository
import kotlinx.coroutines.tasks.await

actual class PushNotificationService(
    private val userRepository: UserRepository
) {
    actual suspend fun registerAndSaveToken(userId: String) {
        try {
            val token = FirebaseMessaging.getInstance().token.await()
            userRepository.saveFcmToken(userId, token)
        } catch (e: Exception) {
            Log.w("PushNotificationService", "Failed to retrieve or save FCM token", e)
        }
    }
}
