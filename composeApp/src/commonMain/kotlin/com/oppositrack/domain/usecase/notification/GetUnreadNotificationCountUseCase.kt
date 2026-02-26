package com.oppositrack.domain.usecase.notification

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.repository.NotificationRepository

class GetUnreadNotificationCountUseCase(
    private val notificationRepository: NotificationRepository
) : ParamsUseCase<String, Int>() {

    override suspend fun execute(params: String): Result<Int> {
        return notificationRepository.getUnreadCount(params)
    }
}
