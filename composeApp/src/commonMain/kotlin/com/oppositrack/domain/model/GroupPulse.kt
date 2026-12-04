package com.oppositrack.domain.model

/**
 * Pulso diario de un grupo para el cliente que pertenece a él (P-18).
 *
 * Responde a "hoy entrenan 8 de tu grupo" sin ranking de marcas: solo cuántos
 * miembros tienen sesión hoy, cuántos ya la han completado, el reto colectivo
 * activo (si lo hay) y el mensaje fijado del grupo (P-08).
 *
 * [trainerName] es opcional: si el perfil del entrenador no se puede resolver,
 * el pulso sigue siendo válido y la UI muestra un genérico.
 */
data class GroupPulse(
    val groupId: String,
    val groupName: String,
    val trainerName: String? = null,
    val memberCount: Int,
    val trainingTodayCount: Int,
    val completedTodayCount: Int,
    val activeChallenge: GroupChallengeProgress? = null,
    val pinnedMessage: PinnedMessage? = null
)

/**
 * Agregados del pulso que calcula la RPC `get_group_pulse` (P-18).
 *
 * Existe porque la RLS de `group_memberships`, `profiles` y `trainings`
 * oculta a un miembro los datos de los demás: contar en cliente daría "1 de
 * 1". El servidor cuenta miembros y sesiones sin devolver identidades.
 */
data class GroupPulseAggregate(
    val memberCount: Int,
    val trainingTodayCount: Int,
    val completedTodayCount: Int,
    val activeChallenge: GroupChallengeProgress? = null
)

/**
 * Progreso del reto colectivo activo.
 *
 * [currentTrainings] es la suma del progreso persistido en
 * `group_challenge_progress`: número total de entrenamientos COMPLETED de los
 * miembros dentro de la ventana del reto. El trigger de servidor (P-19) lo
 * incrementa al completar cada sesión; el pulso no recalcula desde trainings.
 * Dos sesiones del mismo miembro cuentan dos veces (el objetivo es de
 * entrenamientos, no de miembros distintos).
 */
data class GroupChallengeProgress(
    val challenge: GroupChallenge,
    val currentTrainings: Int
) {
    val targetTrainings: Int
        get() = challenge.targetTrainings

    val isTargetReached: Boolean
        get() = currentTrainings >= targetTrainings

    /**
     * Progreso de 0.0 a 1.0, acotado para que la UI no pinte una barra por
     * encima del 100%. Un objetivo no positivo devuelve 0.
     */
    val fraction: Float
        get() = if (targetTrainings <= 0) {
            0f
        } else {
            currentTrainings.coerceIn(0, targetTrainings).toFloat() / targetTrainings
        }
}
