package com.oppositrack.domain.repository

import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.User

/**
 * Repository for authentication operations
 */
interface AuthRepository {

    /**
     * Login with email and password
     */
    suspend fun login(email: String, password: String): Result<User>

    /**
     * Register a new user.
     * Returns [Result.Success] with:
     *   - a non-null [User] if Supabase set the session immediately
     *     (email confirmation disabled — only in dev/testing).
     *   - **null** if the account was created but awaits email confirmation.
     *     The caller should show a "check your email" screen.
     *
     * The profile in 'profiles' is created automatically by the PostgreSQL
     * trigger 'handle_new_auth_user' — the app never inserts directly.
     */
    suspend fun register(
        email: String,
        password: String,
        name: String,
        role: com.oppositrack.domain.model.UserRole,
        acceptedLegal: Boolean,
        invitationCode: String? = null
    ): Result<User?>

    /**
     * Logout current user
     */
    suspend fun logout(): Result<Unit>

    /**
     * Get currently logged in user
     */
    suspend fun getCurrentUser(): Result<User?>

    /**
     * Get current user ID (from auth session only, without full profile)
     */
    suspend fun getCurrentUserId(): String?

    /**
     * Check if user is authenticated
     */
    suspend fun isAuthenticated(): Boolean

    /**
     * Indica si el usuario actual ya aceptó términos y privacidad.
     */
    suspend fun hasAcceptedLegalConsent(): Boolean

    /**
     * Guarda el consentimiento legal en los metadatos de Auth.
     */
    suspend fun acceptLegalConsent(): Result<Unit>

    /**
     * Send password reset email
     */
    suspend fun resetPassword(email: String): Result<Unit>

    /**
     * Update password
     */
    suspend fun updatePassword(oldPassword: String, newPassword: String): Result<Unit>

    /**
     * Complete Google Sign-In after the native Compose-Auth flow has set the session.
     * Reads the current Supabase session, returns the existing profile or creates a new one
     * for first-time Google users (role = CLIENT by default).
     */
    suspend fun signInWithGoogle(): Result<User>
}
