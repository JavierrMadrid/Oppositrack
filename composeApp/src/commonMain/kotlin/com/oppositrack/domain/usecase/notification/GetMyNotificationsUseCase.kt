package com.oppositrack.domain.usecase.notification

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.Notification
import com.oppositrack.domain.repository.NotificationRepository

class GetMyNotificationsUseCase(
    private val notificationRepository: NotificationRepository
) : ParamsUseCase<GetMyNotificationsUseCase.Params, List<Notification>>() {

    data class Params(val userId: String, val limit: Int = 50)

    override suspend fun execute(params: Params): Result<List<Notification>> {
        return notificationRepository.getMyNotifications(params.userId, params.limit)
    }
}
