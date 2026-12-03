package com.oppositrack.presentation.achievements

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Assignment
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.ui.graphics.vector.ImageVector
import com.oppositrack.domain.model.TestResult
import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.TrainingStatus
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/**
 * Catálogo de logros del opositor (F-23).
 *
 * Los logros se calculan a partir de los datos que el cliente ya tiene en la
 * app (entrenamientos completados y resultados registrados). No hay tabla ni
 * flag persistido: la lista se evalúa cada vez que se abre la pantalla, así
 * que nunca se queda desactualizada.
 */
enum class AchievementType {
    FIRST_TRAINING,
    TEN_TRAININGS,
    FIRST_RESULT,
    FIRST_PASS,
    FIVE_TESTS,
    WEEK_STREAK
}

/**
 * Definición estática de un logro: lo que se muestra en la tarjeta.
 *
 * @param icon icono Material que acompaña al logro en su cápsula.
 */
data class AchievementDefinition(
    val type: AchievementType,
    val title: String,
    val description: String,
    val icon: ImageVector
)

/**
 * Estado de un logro para el usuario actual.
 *
 * @param unlocked true si ya cumple la condición.
 * @param progressText texto corto de avance, por ejemplo "3/10 entrenamientos".
 */
data class AchievementState(
    val definition: AchievementDefinition,
    val unlocked: Boolean,
    val progressText: String
)

/**
 * Evaluador puro del catálogo de logros.
 *
 * No consulta repositorios ni depende de Compose más allá del icono de la
 * definición: recibe los datos ya cargados y una referencia de tiempo, lo que
 * permite testearlo con instantes y zonas fijas.
 *
 * Reglas:
 * - FIRST_TRAINING: al menos 1 entrenamiento COMPLETED.
 * - TEN_TRAININGS: al menos 10 entrenamientos COMPLETED.
 * - FIRST_RESULT: al menos 1 resultado registrado.
 * - FIRST_PASS: al menos 1 resultado con `passed = true`.
 * - FIVE_TESTS: resultados en al menos 5 pruebas físicas distintas.
 * - WEEK_STREAK: 7 días consecutivos con al menos un entrenamiento COMPLETED.
 *   El día se calcula en la zona horaria del dispositivo (o la que se pase),
 *   no en UTC.
 */
object AchievementRules {

    /** Días consecutivos necesarios para el logro de racha. */
    const val WEEK_STREAK_DAYS = 7

    /** Número de pruebas distintas para el logro de exploración. */
    const val DISTINCT_TESTS_TARGET = 5

    /** Número de entrenamientos para el logro de constancia. */
    const val TRAININGS_TARGET = 10

    val definitions: List<AchievementDefinition> = listOf(
        AchievementDefinition(
            type = AchievementType.FIRST_TRAINING,
            title = "Primer paso",
            description = "Completa tu primer entrenamiento.",
            icon = Icons.Rounded.FitnessCenter
        ),
        AchievementDefinition(
            type = AchievementType.TEN_TRAININGS,
            title = "Constancia",
            description = "Completa 10 entrenamientos.",
            icon = Icons.Rounded.EmojiEvents
        ),
        AchievementDefinition(
            type = AchievementType.FIRST_RESULT,
            title = "Primera marca",
            description = "Registra tu primer resultado.",
            icon = Icons.AutoMirrored.Rounded.Assignment
        ),
        AchievementDefinition(
            type = AchievementType.FIRST_PASS,
            title = "Apto",
            description = "Consigue tu primer apto.",
            icon = Icons.Rounded.CheckCircle
        ),
        AchievementDefinition(
            type = AchievementType.FIVE_TESTS,
            title = "Explorador",
            description = "Registra resultados en 5 pruebas distintas.",
            icon = Icons.Rounded.Explore
        ),
        AchievementDefinition(
            type = AchievementType.WEEK_STREAK,
            title = "Racha de siete",
            description = "Entrena 7 días seguidos.",
            icon = Icons.Rounded.LocalFireDepartment
        )
    )

    /**
     * Evalúa todo el catálogo en el orden de [definitions].
     *
     * @param now referencia temporal para descartar fechas futuras por desfase
     *   de reloj y para calcular la racha.
     * @param zone zona horaria con la que se agrupan los días de la racha.
     *   Por defecto, la del dispositivo.
     */
    fun evaluateAchievements(
        trainings: List<Training>,
        results: List<TestResult>,
        now: Instant,
        zone: TimeZone = TimeZone.currentSystemDefault()
    ): List<AchievementState> {
        val completedTrainings = trainings.count { it.status == TrainingStatus.COMPLETED }
        val totalResults = results.size
        val passedResults = results.count { it.passed }
        val distinctTests = results
            .map { it.physicalTestId }
            .filter { it.isNotBlank() }
            .distinct()
            .size
        val streak = longestCompletedStreak(trainings, now, zone)

        return definitions.map { definition ->
            when (definition.type) {
                AchievementType.FIRST_TRAINING -> AchievementState(
                    definition = definition,
                    unlocked = completedTrainings >= 1,
                    progressText = progressLabel(
                        current = completedTrainings,
                        target = 1,
                        singular = "entrenamiento",
                        plural = "entrenamientos"
                    )
                )

                AchievementType.TEN_TRAININGS -> AchievementState(
                    definition = definition,
                    unlocked = completedTrainings >= TRAININGS_TARGET,
                    progressText = progressLabel(
                        current = completedTrainings,
                        target = TRAININGS_TARGET,
                        singular = "entrenamiento",
                        plural = "entrenamientos"
                    )
                )

                AchievementType.FIRST_RESULT -> AchievementState(
                    definition = definition,
                    unlocked = totalResults >= 1,
                    progressText = progressLabel(
                        current = totalResults,
                        target = 1,
                        singular = "resultado",
                        plural = "resultados"
                    )
                )

                AchievementType.FIRST_PASS -> AchievementState(
                    definition = definition,
                    unlocked = passedResults >= 1,
                    progressText = progressLabel(
                        current = passedResults,
                        target = 1,
                        singular = "apto",
                        plural = "aptos"
                    )
                )

                AchievementType.FIVE_TESTS -> AchievementState(
                    definition = definition,
                    unlocked = distinctTests >= DISTINCT_TESTS_TARGET,
                    progressText = progressLabel(
                        current = distinctTests,
                        target = DISTINCT_TESTS_TARGET,
                        singular = "prueba",
                        plural = "pruebas"
                    )
                )

                AchievementType.WEEK_STREAK -> AchievementState(
                    definition = definition,
                    unlocked = streak >= WEEK_STREAK_DAYS,
                    progressText = progressLabel(
                        current = streak,
                        target = WEEK_STREAK_DAYS,
                        singular = "día seguido",
                        plural = "días seguidos"
                    )
                )
            }
        }
    }

    /**
     * Racha más larga de días consecutivos con al menos un entrenamiento
     * completado. Los días se agrupan por fecha local; una sesión a las 23:30
     * y otra a las 00:30 cuentan como días distintos si caen en fechas
     * locales distintas.
     */
    fun longestCompletedStreak(
        trainings: List<Training>,
        now: Instant,
        zone: TimeZone = TimeZone.currentSystemDefault()
    ): Int {
        val today = now.toLocalDateTime(zone).date
        val days: List<LocalDate> = trainings
            .asSequence()
            .filter { it.status == TrainingStatus.COMPLETED }
            .mapNotNull { it.completedAt ?: it.updatedAt }
            .map { it.toLocalDateTime(zone).date }
            .filter { it <= today }
            .distinct()
            .sorted()
            .toList()

        if (days.isEmpty()) return 0

        var longest = 1
        var current = 1
        for (index in 1 until days.size) {
            val consecutive = days[index].toEpochDays() - days[index - 1].toEpochDays() == 1L
            current = if (consecutive) current + 1 else 1
            if (current > longest) longest = current
        }
        return longest
    }

    /**
     * Formatea el avance sin pasarse del objetivo ("12/10 entrenamientos"
     * sería confuso) y concordando el singular cuando el objetivo es 1.
     */
    private fun progressLabel(
        current: Int,
        target: Int,
        singular: String,
        plural: String
    ): String {
        val capped = current.coerceIn(0, target)
        val noun = if (target == 1) singular else plural
        return "$capped/$target $noun"
    }
}

/**
 * Atajo de nivel superior para el evaluador, equivalente a
 * [AchievementRules.evaluateAchievements].
 */
fun evaluateAchievements(
    trainings: List<Training>,
    results: List<TestResult>,
    now: Instant,
    zone: TimeZone = TimeZone.currentSystemDefault()
): List<AchievementState> = AchievementRules.evaluateAchievements(
    trainings = trainings,
    results = results,
    now = now,
    zone = zone
)
