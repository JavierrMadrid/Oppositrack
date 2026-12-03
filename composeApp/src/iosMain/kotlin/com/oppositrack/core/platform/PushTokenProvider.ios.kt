package com.oppositrack.core.platform

import com.oppositrack.domain.model.PushTokenInfo

actual fun createPushTokenProvider(): PushTokenProvider = IosPushTokenProvider()

/**
 * iOS todavía no tiene APNs/Firebase configurados. Cuando se active, este
 * provider devolverá el token del dispositivo y se registrará en push_tokens.
 */
private class IosPushTokenProvider : PushTokenProvider {
    override suspend fun getToken(): PushTokenInfo? = null
}
