package com.oppositrack.domain.usecase.notification

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.repository.NotificationRepository

class MarkNotificationReadUseCase(
    private val notificationRepository: NotificationRepository
) : ParamsUseCase<String, Unit>() {

    override suspend fun execute(params: String): Result<Unit> {
        return notificationRepository.markAsRead(params)
    }
}
