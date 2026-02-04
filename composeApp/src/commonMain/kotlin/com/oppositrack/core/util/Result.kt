package com.oppositrack.core.util

/**
 * Sealed class representing the result of an operation that can succeed or fail.
 * This provides functional error handling without throwing exceptions.
 */
sealed class Result<out T> {
    data class Success<T>(val data: T, val message: String? = null) : Result<T>()
    data class Error(val exception: Throwable, val message: String? = null) : Result<Nothing>()

    val isSuccess: Boolean
        get() = this is Success

    val isError: Boolean
        get() = this is Error

    fun getOrNull(): T? = when (this) {
        is Success -> data
        is Error -> null
    }

    fun exceptionOrNull(): Throwable? = when (this) {
        is Success -> null
        is Error -> exception
    }

    inline fun <R> map(transform: (T) -> R): Result<R> = when (this) {
        is Success -> Success(transform(data), message)
        is Error -> Error(exception, message)
    }

    inline fun <R> flatMap(transform: (T) -> Result<R>): Result<R> = when (this) {
        is Success -> transform(data)
        is Error -> Error(exception, message)
    }

    inline fun onSuccess(action: (T) -> Unit): Result<T> {
        if (this is Success) action(data)
        return this
    }

    inline fun onError(action: (Throwable, String?) -> Unit): Result<T> {
        if (this is Error) action(exception, message)
        return this
    }

    companion object {
        fun <T> success(data: T, message: String? = null): Result<T> = Success(data, message)
        fun error(exception: Throwable, message: String? = null): Result<Nothing> =
            Error(exception, message)
    }
}

/**
 * Extension function to safely execute a block and wrap result in Result
 */
inline fun <T> resultOf(block: () -> T): Result<T> = try {
    Result.success(block())
} catch (e: Throwable) {
    Result.error(e, e.message)
}
