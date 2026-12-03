package com.oppositrack.domain.usecase.user

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.User
import com.oppositrack.domain.repository.UserRepository
import kotlinx.datetime.LocalDate

/**
 * Use case to set or clear the client's exam/call date (F-01).
 *
 * A null [Params.examDate] clears the date. Past dates are allowed: the user
 * may register an exam that has already taken place.
 *
 * @param userRepository Repository for user operations
 */
class UpdateExamDateUseCase(
    private val userRepository: UserRepository
) : ParamsUseCase<UpdateExamDateUseCase.Params, User>() {

    override suspend fun execute(params: Params): Result<User> {
        if (params.userId.isBlank()) {
            return Result.error(
                IllegalArgumentException("userId vacío"),
                "No se pudo actualizar la fecha de examen: usuario no válido"
            )
        }

        return userRepository.updateExamDate(
            userId = params.userId,
            examDate = params.examDate
        )
    }

    data class Params(
        val userId: String,
        val examDate: LocalDate?
    )
}
