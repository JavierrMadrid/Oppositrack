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
     * Register a new user
     */
    suspend fun register(
        email: String,
        password: String,
        name: String,
        role: com.oppositrack.domain.model.UserRole
    ): Result<User>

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
     * Send password reset email
     */
    suspend fun resetPassword(email: String): Result<Unit>

    /**
     * Update password
     */
    suspend fun updatePassword(oldPassword: String, newPassword: String): Result<Unit>
}
