package com.oppositrack.presentation.trainer.clientdetail

import com.oppositrack.domain.model.Training
import com.oppositrack.domain.model.TrainingStatus
import com.oppositrack.domain.model.TrainingType
import com.oppositrack.presentation.home.TrainingStatsFilter
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock

/**
 * Cálculos puros de las estadísticas de entrenamientos de un cliente.
 *
 * Se usan en la pestaña Información de la ficha del cliente para pintar los
 * donuts directamente a partir de los entrenamientos que ya llegan en
 * [ClientDetailState.allTrainings], sin volver a pedirlos al repositorio.
 */

/**
 * Devuelve solo los entrenamientos COMPLETED dentro del rango del filtro.
 *
 * - [TrainingStatsFilter.LAST_7_DAYS]: últimos 7 días hasta [today].
 * - [TrainingStatsFilter.MONTHLY]: [selectedMonth] de [selectedYear].
 * - [TrainingStatsFilter.YEARLY]: todo [selectedYear].
 */
private fun filterCompletedByRange(
    trainings: List<Training>,
    filter: TrainingStatsFilter,
    selectedMonth: Int,
    selectedYear: Int,
    today: LocalDate
): List<Training> =
    trainings.filter { training ->
        if (training.status != TrainingStatus.COMPLETED) return@filter false

        val date = training.scheduledDate
            .toLocalDateTime(TimeZone.currentSystemDefault()).date

        when (filter) {
            TrainingStatsFilter.LAST_7_DAYS -> {
                val from = today.minus(6, DateTimeUnit.DAY)
                date >= from && date <= today
            }
            TrainingStatsFilter.MONTHLY ->
                date.month.number == selectedMonth && date.year == selectedYear
            TrainingStatsFilter.YEARLY -> date.year == selectedYear
        }
    }

/**
 * Cuenta los entrenamientos completados por tipo, excluyendo las notas.
 *
 * @return mapa de tipo de entrenamiento a número de sesiones completadas.
 */
fun calculateTrainingTypeStats(
    trainings: List<Training>,
    filter: TrainingStatsFilter,
    selectedMonth: Int,
    selectedYear: Int,
    today: LocalDate = Clock.System.now()
        .toLocalDateTime(TimeZone.currentSystemDefault()).date
): Map<TrainingType, Int> =
    filterCompletedByRange(trainings, filter, selectedMonth, selectedYear, today)
        .filter { it.trainingType != TrainingType.NOTE }
        .groupBy { it.trainingType }
        .mapValues { (_, list) -> list.size }

/**
 * Cuenta las simulaciones de prueba completadas agrupadas por título.
 *
 * @return mapa de título de la prueba a número de simulaciones completadas.
 */
fun calculateTestTypeStats(
    trainings: List<Training>,
    filter: TrainingStatsFilter,
    selectedMonth: Int,
    selectedYear: Int,
    today: LocalDate = Clock.System.now()
        .toLocalDateTime(TimeZone.currentSystemDefault()).date
): Map<String, Int> =
    filterCompletedByRange(trainings, filter, selectedMonth, selectedYear, today)
        .filter { it.trainingType == TrainingType.TEST_SIMULATION }
        .groupBy { it.title }
        .mapValues { (_, list) -> list.size }
