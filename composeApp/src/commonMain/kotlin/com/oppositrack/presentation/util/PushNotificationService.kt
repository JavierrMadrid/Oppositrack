package com.oppositrack.presentation.util

import com.oppositrack.domain.repository.UserRepository

/**
 * Platform-specific service to retrieve and save the device push token (FCM / APNs).
 * Call [registerAndSaveToken] once after user login to store the token in profiles.fcm_token.
 */
expect class PushNotificationService(userRepository: UserRepository) {
    /**
     * Retrieves the current push token for this device and saves it to the user's profile.
     * No-op on platforms where push is not supported.
     */
    suspend fun registerAndSaveToken(userId: String)
}
