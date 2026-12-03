package com.oppositrack.presentation.profile.edit

import com.oppositrack.core.presentation.BaseViewModel
import com.oppositrack.core.presentation.UiEvent
import com.oppositrack.core.presentation.UiState
import com.oppositrack.domain.model.User
import com.oppositrack.domain.model.UserRole
import com.oppositrack.domain.repository.UserRepository
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.user.UpdateExamDateUseCase
import com.oppositrack.domain.usecase.user.UpdateProfileUseCase
import kotlinx.datetime.LocalDate

class EditProfileViewModel(
    private val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val updateProfileUseCase: UpdateProfileUseCase,
    private val updateExamDateUseCase: UpdateExamDateUseCase,
    private val userRepository: UserRepository
) : BaseViewModel<EditProfileState, EditProfileEvent>() {

    override fun initialState() = EditProfileState()

    init {
        load()
    }

    override fun onEvent(event: EditProfileEvent) {
        when (event) {
            is EditProfileEvent.NameChanged -> updateState { copy(name = event.name) }
            is EditProfileEvent.WeightChanged -> updateState { copy(weight = event.weight) }
            is EditProfileEvent.HeightChanged -> updateState { copy(height = event.height) }
            is EditProfileEvent.LocationChanged -> updateState { copy(location = event.location) }
            is EditProfileEvent.DescriptionChanged -> updateState { copy(description = event.description) }
            is EditProfileEvent.AdditionalInfoChanged -> updateState { copy(additionalInfo = event.additionalInfo) }
            is EditProfileEvent.AddSocialLink -> {
                val trimmed = event.url.trim()
                if (trimmed.isNotBlank() && !state.value.socialLinks.contains(trimmed)) {
                    updateState { copy(socialLinks = socialLinks + trimmed) }
                }
            }
            is EditProfileEvent.RemoveSocialLink -> {
                updateState { copy(socialLinks = socialLinks.filter { it != event.url }) }
            }
            is EditProfileEvent.ImagePicked -> uploadImage(event.imageData)
            EditProfileEvent.OpenExamDatePicker -> updateState { copy(showExamDatePicker = true) }
            EditProfileEvent.CloseExamDatePicker -> updateState { copy(showExamDatePicker = false) }
            is EditProfileEvent.ExamDateSelected -> updateState {
                copy(examDate = event.date, showExamDatePicker = false)
            }
            EditProfileEvent.ClearExamDate -> updateState { copy(examDate = null) }
            EditProfileEvent.Save -> save()
            EditProfileEvent.DismissError -> updateState { copy(error = null) }
            EditProfileEvent.DismissSuccess -> updateState { copy(isSaved = false) }
        }
    }

    private fun load() {
        updateState { copy(isLoading = true) }
        launch {
            val result = getCurrentUserUseCase()
            result.handleResult(
                onSuccess = { user ->
                    if (user == null) {
                        updateState { copy(isLoading = false, error = "Usuario no encontrado") }
                        return@handleResult
                    }
                    updateState {
                        copy(
                            isLoading = false,
                            originalUser = user,
                            name = user.name,
                            profileImageUrl = user.profileImageUrl,
                            weight = user.weight?.toString() ?: "",
                            height = user.height?.toString() ?: "",
                            location = user.location ?: "",
                            description = user.description ?: "",
                            additionalInfo = user.additionalInfo ?: "",
                            socialLinks = user.socialLinks,
                            userRole = user.role,
                            examDate = user.examDate
                        )
                    }
                },
                onError = { _, message ->
                    updateState { copy(isLoading = false, error = message) }
                }
            )
        }
    }

    private fun uploadImage(imageData: ByteArray) {
        val userId = state.value.originalUser?.id ?: return
        updateState { copy(isUploadingImage = true) }
        launch {
            val result = userRepository.uploadProfileImage(userId, imageData)
            result.handleResult(
                onSuccess = { url ->
                    updateState { copy(profileImageUrl = url, isUploadingImage = false) }
                },
                onError = { _, message ->
                    updateState { copy(isUploadingImage = false, error = message) }
                }
            )
        }
    }

    private fun save() {
        val currentState = state.value
        val originalUser = currentState.originalUser ?: return
        val userId = originalUser.id

        // Validate required fields
        if (currentState.name.isBlank()) {
            updateState { copy(error = "El nombre es obligatorio") }
            return
        }

        // F-01: la fecha de examen se persiste aparte, solo si cambió.
        val examDateChanged = currentState.examDate != originalUser.examDate

        updateState { copy(isSaving = true, error = null) }

        launch {
            val result = updateProfileUseCase(
                UpdateProfileUseCase.Params(
                    userId = userId,
                    name = currentState.name.trim(),
                    profileImageUrl = currentState.profileImageUrl,
                    weight = currentState.weight.toFloatOrNull(),
                    height = currentState.height.toFloatOrNull(),
                    location = currentState.location.takeIf { it.isNotBlank() },
                    description = currentState.description.takeIf { it.isNotBlank() },
                    socialLinks = currentState.socialLinks.takeIf { it.isNotEmpty() },
                    additionalInfo = currentState.additionalInfo.takeIf { it.isNotBlank() }
                )
            )

            result.handleResult(
                onSuccess = { updatedUser ->
                    if (!examDateChanged) {
                        updateState {
                            copy(isSaving = false, isSaved = true, originalUser = updatedUser)
                        }
                        return@handleResult
                    }

                    updateState { copy(isSavingExamDate = true) }
                    val examDateResult = updateExamDateUseCase(
                        UpdateExamDateUseCase.Params(
                            userId = userId,
                            examDate = currentState.examDate
                        )
                    )

                    examDateResult.handleResult(
                        onSuccess = { user ->
                            updateState {
                                copy(
                                    isSaving = false,
                                    isSavingExamDate = false,
                                    isSaved = true,
                                    originalUser = user,
                                    examDate = user.examDate
                                )
                            }
                        },
                        onError = { _, message ->
                            // El perfil sí se guardó: no navegamos y avisamos del fallo.
                            updateState {
                                copy(
                                    isSaving = false,
                                    isSavingExamDate = false,
                                    originalUser = updatedUser,
                                    error = message
                                        ?: "No se pudo guardar la fecha de examen. Inténtalo de nuevo."
                                )
                            }
                        }
                    )
                },
                onError = { _, message ->
                    updateState { copy(isSaving = false, error = message) }
                }
            )
        }
    }
}

data class EditProfileState(
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val isSaved: Boolean = false,
    val isUploadingImage: Boolean = false,
    val isSavingExamDate: Boolean = false,
    val originalUser: User? = null,
    val userRole: UserRole = UserRole.CLIENT,
    // Editable fields
    val name: String = "",
    val profileImageUrl: String? = null,
    val weight: String = "",       // String for TextField
    val height: String = "",       // String for TextField
    val location: String = "",
    val description: String = "",
    val additionalInfo: String = "",
    val socialLinks: List<String> = emptyList(),
    // F-01: fecha del examen (solo CLIENT)
    val examDate: LocalDate? = null,
    val showExamDatePicker: Boolean = false,
    val error: String? = null
) : UiState {
    val isTrainer: Boolean get() = userRole == UserRole.TRAINER
    val canSave: Boolean get() = name.isNotBlank() && !isSaving && !isUploadingImage && !isSavingExamDate
    val isExamDateDirty: Boolean get() = examDate != originalUser?.examDate
}

sealed class EditProfileEvent : UiEvent {
    data class NameChanged(val name: String) : EditProfileEvent()
    data class WeightChanged(val weight: String) : EditProfileEvent()
    data class HeightChanged(val height: String) : EditProfileEvent()
    data class LocationChanged(val location: String) : EditProfileEvent()
    data class DescriptionChanged(val description: String) : EditProfileEvent()
    data class AdditionalInfoChanged(val additionalInfo: String) : EditProfileEvent()
    data class AddSocialLink(val url: String) : EditProfileEvent()
    data class RemoveSocialLink(val url: String) : EditProfileEvent()
    data class ImagePicked(val imageData: ByteArray) : EditProfileEvent()
    data object OpenExamDatePicker : EditProfileEvent()
    data object CloseExamDatePicker : EditProfileEvent()
    data class ExamDateSelected(val date: LocalDate) : EditProfileEvent()
    data object ClearExamDate : EditProfileEvent()
    data object Save : EditProfileEvent()
    data object DismissError : EditProfileEvent()
    data object DismissSuccess : EditProfileEvent()
}
