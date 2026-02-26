package com.oppositrack.presentation.util

import com.oppositrack.domain.repository.UserRepository
import platform.Foundation.NSUserDefaults
import platform.UIKit.UIApplication
import platform.UIKit.UIUserNotificationSettings
import platform.UIKit.UIUserNotificationType

/**
 * iOS actual.
 *
 * Push registration flow on iOS:
 *  1. Call [registerAndSaveToken] after login.
 *  2. The method triggers UIApplication.registerForRemoteNotifications().
 *  3. The iOS AppDelegate receives the APNs device token in
 *     `application(_:didRegisterForRemoteNotificationsWithDeviceToken:)`,
 *     converts it to hex and saves it via [ApnsTokenStorage.save].
 *  4. Next time [registerAndSaveToken] is called (e.g., on next launch) the
 *     stored token is uploaded to profiles.fcm_token so that the Edge Function
 *     can route notifications through APNs.
 *
 * Note: On iOS the Supabase Edge Function must also handle APNs delivery in
 * addition to FCM. For MVP, the backend sends FCM only; APNs can be added later.
 */
actual class PushNotificationService(
    private val userRepository: UserRepository
) {
    actual suspend fun registerAndSaveToken(userId: String) {
        // Request permission and register with APNs
        val settings = UIUserNotificationSettings.settingsForTypes(
            types = UIUserNotificationType.UIUserNotificationTypeAlert or
                    UIUserNotificationType.UIUserNotificationTypeBadge or
                    UIUserNotificationType.UIUserNotificationTypeSound,
            categories = null
        )
        UIApplication.sharedApplication.registerUserNotificationSettings(settings)
        UIApplication.sharedApplication.registerForRemoteNotifications()

        // If a token was already stored by the AppDelegate, upload it now
        val storedToken = ApnsTokenStorage.load()
        if (storedToken != null) {
            userRepository.saveFcmToken(userId, storedToken)
        }
    }
}

/**
 * Simple storage for the APNs hex token. The iOS AppDelegate should call
 * [save] inside `application(_:didRegisterForRemoteNotificationsWithDeviceToken:)`.
 */
object ApnsTokenStorage {
    private const val KEY = "apns_device_token"

    fun save(hexToken: String) {
        NSUserDefaults.standardUserDefaults.setObject(hexToken, KEY)
    }

    fun load(): String? =
        NSUserDefaults.standardUserDefaults.stringForKey(KEY)
}
