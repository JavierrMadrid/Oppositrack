package com.oppositrack.presentation.notifications

import com.oppositrack.domain.model.Notification
import com.oppositrack.domain.model.NotificationType
import com.oppositrack.presentation.navigation.Screen
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

/**
 * Tests puros del mapeo notificación -> pantalla. Cubren los 14 tipos, con y
 * sin entidad relacionada, sin depender del reloj ni de la base de datos.
 * Las de ajuste (P-07) abren la pantalla de solicitudes, que es role-aware; el
 * reto completado (P-19) abre el pulso del grupo.
 */
class NotificationNavigationTest {

    private val createdAt = Instant.parse("2026-01-01T10:00:00Z")

    private fun notification(
        type: NotificationType,
        relatedEntityId: String? = null
    ) = Notification(
        id = "notification-1",
        userId = "user-1",
        type = type,
        title = "Título",
        message = "Mensaje",
        relatedEntityId = relatedEntityId,
        createdAt = createdAt
    )

    private val trainingTypes = listOf(
        NotificationType.TRAINING_ASSIGNED,
        NotificationType.TRAINING_UPDATED,
        NotificationType.TRAINING_COMPLETED,
        NotificationType.TRAINING_REMINDER,
        NotificationType.COMMENT_ADDED,
        NotificationType.TEST_RESULT_ADDED,
        NotificationType.PROGRESS_MILESTONE
    )

    // =========================================================================
    // TIPOS DE ENTRENAMIENTO -> detalle del entrenamiento
    // =========================================================================

    @Test
    fun `training notifications open the related training detail`() {
        trainingTypes.forEach { type ->
            val screen = notification(type, relatedEntityId = "training-42").toNavigationScreen()

            assertEquals(
                Screen.TrainingDetail(trainingId = "training-42"),
                screen,
                "El tipo $type debe abrir el detalle del entrenamiento"
            )
        }
    }

    @Test
    fun `training notifications open detail in read-only mode`() {
        val screen = notification(
            NotificationType.TRAINING_ASSIGNED,
            relatedEntityId = "training-42"
        ).toNavigationScreen() as Screen.TrainingDetail

        assertFalse(screen.isEditMode)
    }

    @Test
    fun `training notifications without related id have no destination`() {
        trainingTypes.forEach { type ->
            assertNull(
                notification(type, relatedEntityId = null).toNavigationScreen(),
                "El tipo $type sin id no debe navegar"
            )
        }
    }

    // =========================================================================
    // INVITACIÓN DE GRUPO -> Mi Entrenador
    // =========================================================================

    @Test
    fun `group invitation opens trainer info`() {
        assertEquals(
            Screen.TrainerInfo,
            notification(NotificationType.GROUP_INVITATION, relatedEntityId = "group-7").toNavigationScreen()
        )
    }

    @Test
    fun `group invitation opens trainer info even without related id`() {
        assertEquals(
            Screen.TrainerInfo,
            notification(NotificationType.GROUP_INVITATION, relatedEntityId = null).toNavigationScreen()
        )
    }

    // =========================================================================
    // TIPOS INFORMATIVOS -> solo marcar como leída
    // =========================================================================

    @Test
    fun `adjustment notifications open the adjustment requests screen`() {
        listOf(
            NotificationType.ADJUSTMENT_REQUESTED,
            NotificationType.ADJUSTMENT_RESOLVED
        ).forEach { type ->
            assertEquals(
                Screen.AdjustmentRequests,
                notification(type, relatedEntityId = "request-1").toNavigationScreen(),
                "El tipo $type debe abrir las solicitudes de ajuste"
            )
            // La pantalla muestra la lista completa: el id no es obligatorio.
            assertEquals(
                Screen.AdjustmentRequests,
                notification(type, relatedEntityId = null).toNavigationScreen()
            )
        }
    }

    @Test
    fun `checklist reminder opens the call detail`() {
        assertEquals(
            Screen.OppositionCallDetail(callId = "call-9"),
            notification(NotificationType.CHECKLIST_REMINDER, relatedEntityId = "call-9")
                .toNavigationScreen()
        )
        assertNull(
            notification(NotificationType.CHECKLIST_REMINDER, relatedEntityId = null)
                .toNavigationScreen()
        )
    }

    @Test
    fun `challenge completed opens the group pulse`() {
        assertEquals(
            Screen.GroupPulse(groupId = "group-7"),
            notification(NotificationType.CHALLENGE_COMPLETED, relatedEntityId = "group-7")
                .toNavigationScreen()
        )
        assertNull(
            notification(NotificationType.CHALLENGE_COMPLETED, relatedEntityId = null)
                .toNavigationScreen()
        )
    }

    @Test
    fun `subscription expiring notification has no destination`() {
        assertNull(
            notification(NotificationType.SUBSCRIPTION_EXPIRING, relatedEntityId = "subscription-1")
                .toNavigationScreen()
        )
        assertNull(
            notification(NotificationType.SUBSCRIPTION_EXPIRING, relatedEntityId = null)
                .toNavigationScreen()
        )
    }

    @Test
    fun `general notification has no destination`() {
        assertNull(
            notification(NotificationType.GENERAL, relatedEntityId = "entity-1").toNavigationScreen()
        )
        assertNull(
            notification(NotificationType.GENERAL, relatedEntityId = null).toNavigationScreen()
        )
    }

    @Test
    fun `every notification type is covered by the mapping`() {
        assertEquals(14, NotificationType.entries.size)

        NotificationType.entries.forEach { type ->
            val screen = notification(type, relatedEntityId = "entity-1").toNavigationScreen()
            val shouldNavigate = type != NotificationType.SUBSCRIPTION_EXPIRING &&
                type != NotificationType.GENERAL

            if (shouldNavigate) {
                assertTrue(screen != null, "El tipo $type con id debe tener destino")
            } else {
                assertNull(screen, "El tipo informativo $type no debe navegar")
            }
        }
    }
}
