package com.oppositrack.data.repository

import com.oppositrack.core.data.SupabaseClientProvider
import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.PushPlatform
import com.oppositrack.domain.model.PushTokenInfo
import com.oppositrack.domain.repository.PushTokenRepository
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Registra el token FCM del dispositivo en `public.push_tokens`.
 *
 * La tabla tiene RLS de propietario: el `user_id` del payload debe coincidir
 * con el usuario autenticado. La Edge Function de push la lee con service_role.
 */
class PushTokenRepositoryImp : PushTokenRepository {

    private val supabase = SupabaseClientProvider.client
    private val auth = supabase.auth
    private val postgrest = supabase.postgrest

    override suspend fun register(token: PushTokenInfo): Result<Unit> {
        return try {
            val userId = auth.currentSessionOrNull()?.user?.id
                ?: return Result.error(
                    IllegalStateException("No session"),
                    "No hay sesión activa"
                )

            postgrest.from("push_tokens").upsert(
                PushTokenDto(
                    userId = userId,
                    token = token.token,
                    platform = token.platform.toDatabaseValue()
                )
            ) {
                onConflict = "user_id,token"
            }

            Result.success(Unit)
        } catch (e: Exception) {
            Result.error(e, "No se pudo registrar el token de notificaciones")
        }
    }

    override suspend fun unregister(token: String): Result<Unit> {
        return try {
            postgrest.from("push_tokens").delete {
                filter {
                    eq("token", token)
                }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.error(e, "No se pudo eliminar el token de notificaciones")
        }
    }
}

private fun PushPlatform.toDatabaseValue(): String = when (this) {
    PushPlatform.ANDROID -> "android"
    PushPlatform.IOS -> "ios"
}

@Serializable
private data class PushTokenDto(
    @SerialName("user_id") val userId: String,
    val token: String,
    val platform: String
)
