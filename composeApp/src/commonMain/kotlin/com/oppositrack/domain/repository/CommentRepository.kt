package com.oppositrack.domain.repository

import com.oppositrack.core.util.Result
import com.oppositrack.domain.model.Comment
import com.oppositrack.domain.model.TrainerFeedback

/**
 * Repositorio de comentarios anclados (P-06).
 *
 * Un comentario se ancla exactamente a una sesion ([addTrainingComment]) o a
 * una marca ([addResultComment]). El feed de Inicio combina ambos anclas.
 */
interface CommentRepository {

    /**
     * Comenta una sesion. El ancla visibility (cliente dueno, entrenador
     * personal o de grupo) la impone RLS en Supabase.
     */
    suspend fun addTrainingComment(
        trainingId: String,
        authorId: String,
        content: String
    ): Result<Comment>

    /**
     * Comenta una marca. Mismo criterio de visibilidad que la sesion, sin
     * exigir que la marca tenga un entrenamiento asociado.
     */
    suspend fun addResultComment(
        testResultId: String,
        authorId: String,
        content: String
    ): Result<Comment>

    /**
     * Comentarios de una marca, ordenados del mas antiguo al mas reciente.
     */
    suspend fun getCommentsForResult(testResultId: String): Result<List<Comment>>

    /**
     * Ultimos comentarios de entrenador sobre las sesiones y marcas del
     * cliente, para Inicio. Excluye los escritos por el propio cliente y
     * devuelve como maximo [limit] (1..10).
     */
    suspend fun getRecentTrainerFeedback(
        clientId: String,
        limit: Int = 3
    ): Result<List<TrainerFeedback>>
}
