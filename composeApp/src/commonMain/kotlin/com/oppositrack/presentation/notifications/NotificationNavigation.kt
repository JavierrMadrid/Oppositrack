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
 * - Las solicitudes de ajuste (P-07) abren la pantalla de solicitudes. Es una
 *   sola ruta para los dos roles: la sesión decide si se ve la cola del
 *   entrenador o el historial del cliente. El id de la solicitud no se usa
 *   como ancla porque la pantalla siempre muestra la lista completa.
 * - Un reto de grupo completado (P-19) abre el pulso del grupo indicado en
 *   [Notification.relatedEntityId]; el id es el del grupo, no el del reto.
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

    // P-07 · el cliente abrirá su historial y el entrenador su cola pendiente.
    NotificationType.ADJUSTMENT_REQUESTED,
    NotificationType.ADJUSTMENT_RESOLVED -> Screen.AdjustmentRequests

    // P-16 · recordatorio del checklist: abre el detalle de la convocatoria.
    NotificationType.CHECKLIST_REMINDER ->
        relatedEntityId?.let { Screen.OppositionCallDetail(callId = it) }

    // P-19 · reto completado: related_entity_id es el groupId del reto.
    NotificationType.CHALLENGE_COMPLETED ->
        relatedEntityId?.let { Screen.GroupPulse(groupId = it) }

    NotificationType.SUBSCRIPTION_EXPIRING,
    NotificationType.GENERAL -> null
}
