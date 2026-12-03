package com.oppositrack.data.repository

import com.oppositrack.core.data.SupabaseClientProvider
import com.oppositrack.core.util.Result
import com.oppositrack.domain.repository.PendingInvitationRepository
import io.github.jan.supabase.auth.auth
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/**
 * Lee y limpia `pending_invite_code` de auth.users.user_metadata.
 */
class PendingInvitationRepositoryImp : PendingInvitationRepository {

    private val auth = SupabaseClientProvider.client.auth

    override suspend fun getCode(): String? {
        return try {
            auth.currentSessionOrNull()
                ?.user
                ?.userMetadata
                ?.get("pending_invite_code")
                ?.jsonPrimitive
                ?.contentOrNull
                ?.takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    override suspend fun clearCode(): Result<Unit> {
        return try {
            auth.updateUser {
                data = buildJsonObject {
                    put("pending_invite_code", "")
                }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.error(e, "No se pudo limpiar el código de invitación")
        }
    }
}
