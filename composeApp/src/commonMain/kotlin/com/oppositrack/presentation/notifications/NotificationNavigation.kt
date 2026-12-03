package com.oppositrack.presentation.notifications

import com.oppositrack.domain.model.Notification
import com.oppositrack.domain.model.NotificationType
import com.oppositrack.presentation.navigation.Screen

/**
 * Traduce una notificación a la pantalla que debe abrir al pulsarla.
 *
 * - Entrenamientos, comentarios, resultados e hitos abren el detalle del
 *   entrenamiento indicado en [Notification.relatedEntityId].
 * - Una invitación de grupo lleva a "Mi Entrenador".
 * - Las informativas (suscripción y generales) no navegan: solo se marcan
 *   como leídas.
 *
 * Devuelve null cuando no hay destino (tipo informativo o falta el id).
 */
fun Notification.toNavigationScreen(): Screen? = when (type) {
    NotificationType.TRAINING_ASSIGNED,
    NotificationType.TRAINING_UPDATED,
    NotificationType.TRAINING_COMPLETED,
    NotificationType.TRAINING_REMINDER,
    NotificationType.COMMENT_ADDED,
    NotificationType.TEST_RESULT_ADDED,
    NotificationType.PROGRESS_MILESTONE ->
        relatedEntityId?.let { Screen.TrainingDetail(trainingId = it) }

    NotificationType.GROUP_INVITATION -> Screen.TrainerInfo

    NotificationType.SUBSCRIPTION_EXPIRING,
    NotificationType.GENERAL -> null
}
