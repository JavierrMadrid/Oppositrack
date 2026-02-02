package com.oppositrack.core.domain

import com.oppositrack.core.util.Result
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Base interface for use cases that execute business logic
 */
interface UseCase<in Params, out T> {
    suspend operator fun invoke(params: Params): Result<T>
}

/**
 * Base class for use cases with no parameters
 */
abstract class NoParamsUseCase<out T>(
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default
) {
    suspend operator fun invoke(): Result<T> = withContext(dispatcher) {
        execute()
    }

    protected abstract suspend fun execute(): Result<T>
}

/**
 * Base class for use cases with parameters
 */
abstract class ParamsUseCase<in Params, out T>(
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default
) {
    suspend operator fun invoke(params: Params): Result<T> = withContext(dispatcher) {
        execute(params)
    }

    protected abstract suspend fun execute(params: Params): Result<T>
}
