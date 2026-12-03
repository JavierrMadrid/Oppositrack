package com.oppositrack.data.repository

import com.oppositrack.core.data.SupabaseClientProvider
import com.oppositrack.core.util.Result
import com.oppositrack.domain.repository.AccountDataRepository
import io.github.jan.supabase.functions.functions
import io.ktor.client.statement.bodyAsText

/**
 * Implementación con Edge Functions:
 * - `export-account-data`: JSON completo de los datos del usuario.
 * - `delete-account`: borra auth.users y el avatar con service_role.
 */
class AccountDataRepositoryImp : AccountDataRepository {

    private val functions = SupabaseClientProvider.client.functions

    override suspend fun exportData(): Result<String> {
        return try {
            val response = functions.invoke("export-account-data")
            Result.success(response.bodyAsText())
        } catch (e: Exception) {
            Result.error(e, "No se pudieron exportar tus datos")
        }
    }

    override suspend fun deleteAccount(): Result<Unit> {
        return try {
            functions.invoke("delete-account")
            Result.success(Unit)
        } catch (e: Exception) {
            Result.error(e, "No se pudo eliminar la cuenta")
        }
    }
}
