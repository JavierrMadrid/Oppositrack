package com.oppositrack.domain.usecase.user

import com.oppositrack.core.domain.ParamsUseCase
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.User
import com.oppositrack.domain.repository.UserRepository

class UpdateProfileUseCase(
    private val userRepository: UserRepository
) : ParamsUseCase<UpdateProfileUseCase.Params, User>() {

    data class Params(
        val userId: String,
        val name: String? = null,
        val profileImageUrl: String? = null,
        // CLIENT fields
        val weight: Float? = null,
        val height: Float? = null,
        val location: String? = null,
        // TRAINER fields
        val description: String? = null,
        val socialLinks: List<String>? = null,
        // Both roles
        val additionalInfo: String? = null
    )

    override suspend fun execute(params: Params): Result<User> {
        if (params.name != null && params.name.isBlank()) {
            return Result.error(
                IllegalArgumentException("El nombre no puede estar vacío"),
                "El nombre no puede estar vacío"
            )
        }

        return userRepository.updateProfile(
            userId = params.userId,
            name = params.name,
            profileImageUrl = params.profileImageUrl,
            weight = params.weight,
            height = params.height,
            location = params.location,
            description = params.description,
            socialLinks = params.socialLinks,
            additionalInfo = params.additionalInfo
        )
    }
}
