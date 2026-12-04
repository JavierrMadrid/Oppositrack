package com.oppositrack.presentation.calls

import com.oppositrack.domain.model.CallScore
import com.oppositrack.domain.model.PhysicalTest
import com.oppositrack.domain.model.ScoreGender
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.datetime.LocalDate

/** Edad máxima razonable para una banda de oposición. */
const val MAX_BAND_AGE = 120

/** Longitud máxima de la fuente del baremo. */
const val MAX_SCORE_SOURCE_LENGTH = 200

/**
 * Formulario de una banda del baremo (P-13).
 *
 * Los números se guardan como texto mientras se editan para no pelear con el
 * teclado; la validación los convierte a [Double]/[Int] al aceptar.
 */
data class ScoreBandForm(
    val editingIndex: Int? = null,
    val physicalTestId: String = "",
    val gender: ScoreGender = ScoreGender.ALL,
    val ageMin: String = "",
    val ageMax: String = "",
    val cutValue: String = "",
    val coefficient: String = "",
    val maxPoints: String = "",
    val source: String = "",
    val sourceDate: LocalDate? = null,
    val errors: ScoreBandErrors = ScoreBandErrors()
) {
    val isEditing: Boolean get() = editingIndex != null
}

/** Errores inline del formulario de banda. */
data class ScoreBandErrors(
    val physicalTestId: String? = null,
    val ageMin: String? = null,
    val ageMax: String? = null,
    val cutValue: String? = null,
    val coefficient: String? = null,
    val maxPoints: String? = null,
    val duplicate: String? = null
) {
    val hasErrors: Boolean
        get() = physicalTestId != null || ageMin != null || ageMax != null ||
            cutValue != null || coefficient != null || maxPoints != null ||
            duplicate != null
}

/** Valores ya normalizados de una banda válida. */
data class ScoreBandValues(
    val physicalTestId: String,
    val gender: ScoreGender,
    val ageMin: Int?,
    val ageMax: Int?,
    val cutValue: Double,
    val coefficient: Double,
    val maxPoints: Double?,
    val source: String?,
    val sourceDate: LocalDate?
)

/** Resultado de validar el formulario: valores si es válido y errores si no. */
data class ScoreBandValidation(
    val values: ScoreBandValues?,
    val errors: ScoreBandErrors
) {
    val isValid: Boolean get() = values != null
}

/**
 * Valida una banda contra las pruebas de la oposición y el resto del baremo.
 *
 * [otherScores] son las bandas que ya están en el borrador excluyendo la que
 * se está editando; con ellas se detecta un duplicado antes de llamar al caso
 * de uso. Es una función pura: no toca red ni reloj.
 */
fun validateScoreBand(
    form: ScoreBandForm,
    otherScores: List<CallScore>,
    tests: List<PhysicalTest>
): ScoreBandValidation {
    var physicalTestError: String? = null
    var ageMinError: String? = null
    var ageMaxError: String? = null
    var cutError: String? = null
    var coefficientError: String? = null
    var maxPointsError: String? = null
    var duplicateError: String? = null

    val testId = form.physicalTestId.trim()
    when {
        tests.isEmpty() ->
            physicalTestError = "La oposición no tiene pruebas físicas configuradas"
        testId.isEmpty() ->
            physicalTestError = "Elige la prueba"
        tests.none { it.id == testId } ->
            physicalTestError = "Elige una prueba de esta oposición"
    }

    val ageMin = if (form.ageMin.isBlank()) {
        null
    } else {
        parseIntegerInput(form.ageMin)?.also { value ->
            when {
                value < 0 -> ageMinError = "La edad no puede ser negativa"
                value > MAX_BAND_AGE -> ageMinError = "Revisa la edad mínima"
            }
        } ?: run {
            ageMinError = "Escribe una edad válida"
            null
        }
    }

    val ageMax = if (form.ageMax.isBlank()) {
        null
    } else {
        parseIntegerInput(form.ageMax)?.also { value ->
            when {
                value < 0 -> ageMaxError = "La edad no puede ser negativa"
                value > MAX_BAND_AGE -> ageMaxError = "Revisa la edad máxima"
            }
        } ?: run {
            ageMaxError = "Escribe una edad válida"
            null
        }
    }

    if (
        ageMinError == null && ageMaxError == null &&
        ageMin != null && ageMax != null && ageMin > ageMax
    ) {
        ageMaxError = "Debe ser igual o mayor que la edad mínima"
    }

    val cutValue = parseDecimalInput(form.cutValue)
    when {
        form.cutValue.isBlank() -> cutError = "Indica el corte"
        cutValue == null -> cutError = "Escribe un número válido"
        cutValue < 0.0 -> cutError = "El corte no puede ser negativo"
    }

    val coefficient = parseDecimalInput(form.coefficient)
    when {
        form.coefficient.isBlank() -> coefficientError = "Indica el coeficiente"
        coefficient == null -> coefficientError = "Escribe un número válido"
        coefficient < 0.0 -> coefficientError = "El coeficiente no puede ser negativo"
    }

    val maxPoints = if (form.maxPoints.isBlank()) {
        null
    } else {
        parseDecimalInput(form.maxPoints)?.also { value ->
            if (value <= 0.0) maxPointsError = "Debe ser mayor que 0"
        } ?: run {
            maxPointsError = "Escribe un número válido"
            null
        }
    }

    if (
        physicalTestError == null && ageMinError == null && ageMaxError == null &&
        otherScores.any { existing ->
            existing.physicalTestId == testId &&
                existing.gender == form.gender &&
                existing.ageMin == ageMin &&
                existing.ageMax == ageMax
        }
    ) {
        duplicateError =
            "Ya hay una banda para esta prueba, género y tramo de edad"
    }

    val errors = ScoreBandErrors(
        physicalTestId = physicalTestError,
        ageMin = ageMinError,
        ageMax = ageMaxError,
        cutValue = cutError,
        coefficient = coefficientError,
        maxPoints = maxPointsError,
        duplicate = duplicateError
    )

    val values = if (errors.hasErrors) {
        null
    } else {
        ScoreBandValues(
            physicalTestId = testId,
            gender = form.gender,
            ageMin = ageMin,
            ageMax = ageMax,
            cutValue = cutValue!!,
            coefficient = coefficient!!,
            maxPoints = maxPoints,
            source = form.source.trim().takeIf { it.isNotEmpty() },
            sourceDate = form.sourceDate
        )
    }

    return ScoreBandValidation(values = values, errors = errors)
}

/** Construye la fila de dominio a partir de los valores validados. */
fun ScoreBandValues.toCallScore(
    callId: String,
    id: String = "",
    now: Instant = Clock.System.now()
): CallScore = CallScore(
    id = id,
    callId = callId,
    physicalTestId = physicalTestId,
    gender = gender,
    ageMin = ageMin,
    ageMax = ageMax,
    cutValue = cutValue,
    coefficient = coefficient,
    maxPoints = maxPoints,
    source = source,
    sourceDate = sourceDate,
    createdAt = now,
    updatedAt = now
)

/** Formulario vacío listo para añadir una banda. */
fun emptyScoreBandForm(tests: List<PhysicalTest>): ScoreBandForm = ScoreBandForm(
    physicalTestId = tests.firstOrNull()?.id.orEmpty()
)

/** Formulario precargado con una banda existente de [draftScores]. */
fun scoreBandFormFor(score: CallScore, index: Int): ScoreBandForm = ScoreBandForm(
    editingIndex = index,
    physicalTestId = score.physicalTestId,
    gender = score.gender,
    ageMin = score.ageMin?.toString().orEmpty(),
    ageMax = score.ageMax?.toString().orEmpty(),
    cutValue = scoreInputText(score.cutValue),
    coefficient = scoreInputText(score.coefficient),
    maxPoints = score.maxPoints?.let(::scoreInputText).orEmpty(),
    source = score.source.orEmpty(),
    sourceDate = score.sourceDate
)
