package com.oppositrack.domain.usecase.auth

import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.User
import com.oppositrack.domain.repository.AuthRepository

/**
 * Completa el inicio de sesión con Google después de que Credential Manager haya
 * establecido la sesión en el cliente de Supabase.
 * Obtiene el perfil existente o crea uno nuevo para usuarios que acceden
 * por primera vez con Google (rol CLIENT por defecto).
 */
class SignInWithGoogleUseCase(private val authRepository: AuthRepository) {
    suspend operator fun invoke(): Result<User> = authRepository.signInWithGoogle()
}
