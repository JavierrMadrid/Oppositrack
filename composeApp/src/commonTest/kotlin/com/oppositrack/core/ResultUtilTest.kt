package com.oppositrack.core

import com.oppositrack.core.util.Result
import com.oppositrack.core.util.resultOf
import kotlin.test.*

/**
 * Tests for the Result sealed class and resultOf utility.
 *
 * ✅ Pure unit tests — no coroutines, no repositories, no I/O.
 */
class ResultUtilTest {

    // =========================================================================
    // SUCCESS
    // =========================================================================

    @Test
    fun `Result success creates Success instance`() {
        val result = Result.success("hello")

        assertTrue(result.isSuccess)
        assertFalse(result.isError)
        assertEquals("hello", result.getOrNull())
        assertNull(result.exceptionOrNull())
    }

    @Test
    fun `Result success with message stores message`() {
        val result = Result.success(42, message = "Operation completed")

        assertTrue(result.isSuccess)
        val success = result as Result.Success
        assertEquals(42, success.data)
        assertEquals("Operation completed", success.message)
    }

    @Test
    fun `Result success with null value is valid`() {
        val result = Result.success<String?>(null)

        assertTrue(result.isSuccess)
        assertNull(result.getOrNull())
    }

    // =========================================================================
    // ERROR
    // =========================================================================

    @Test
    fun `Result error creates Error instance`() {
        val exception = RuntimeException("Something went wrong")
        val result = Result.error(exception, "Friendly message")

        assertFalse(result.isSuccess)
        assertTrue(result.isError)
        assertNull(result.getOrNull())
        assertEquals(exception, result.exceptionOrNull())
    }

    @Test
    fun `Result error stores exception and message`() {
        val exception = IllegalStateException("State error")
        val result = Result.error(exception, "El estado es inválido")

        val error = result as Result.Error
        assertEquals(exception, error.exception)
        assertEquals("El estado es inválido", error.message)
    }

    @Test
    fun `Result error without message has null message`() {
        val result = Result.error(Exception("raw error"))

        val error = result as Result.Error
        assertNull(error.message)
    }

    // =========================================================================
    // MAP
    // =========================================================================

    @Test
    fun `Result map transforms Success value`() {
        val result = Result.success(5)
        val mapped = result.map { it * 2 }

        assertTrue(mapped.isSuccess)
        assertEquals(10, mapped.getOrNull())
    }

    @Test
    fun `Result map propagates Error unchanged`() {
        val exception = Exception("original error")
        val result: Result<Int> = Result.error(exception, "error message")
        val mapped = result.map { it * 2 }

        assertTrue(mapped.isError)
        assertEquals(exception, mapped.exceptionOrNull())
    }

    @Test
    fun `Result map can change type`() {
        val result = Result.success(42)
        val mapped = result.map { it.toString() }

        assertEquals("42", mapped.getOrNull())
    }

    // =========================================================================
    // FLATMAP
    // =========================================================================

    @Test
    fun `Result flatMap chains successful operations`() {
        val result = Result.success(10)
        val chained = result.flatMap { value ->
            Result.success(value + 5)
        }

        assertTrue(chained.isSuccess)
        assertEquals(15, chained.getOrNull())
    }

    @Test
    fun `Result flatMap short-circuits on first Error`() {
        val result: Result<Int> = Result.error(Exception("first error"), "first")
        val chained = result.flatMap { value ->
            Result.success(value + 5)
        }

        assertTrue(chained.isError)
        assertEquals("first", (chained as Result.Error).message)
    }

    @Test
    fun `Result flatMap can return Error from transform`() {
        val result = Result.success(5)
        val chained = result.flatMap { _ ->
            Result.error(Exception("transform failed"), "transform error")
        }

        assertTrue(chained.isError)
        assertEquals("transform error", (chained as Result.Error).message)
    }

    // =========================================================================
    // ON SUCCESS / ON ERROR
    // =========================================================================

    @Test
    fun `Result onSuccess executes action on Success`() {
        var called = false
        var receivedValue = 0

        Result.success(42).onSuccess { value ->
            called = true
            receivedValue = value
        }

        assertTrue(called)
        assertEquals(42, receivedValue)
    }

    @Test
    fun `Result onSuccess does NOT execute action on Error`() {
        var called = false

        val result: Result<Int> = Result.error(Exception("error"))
        result.onSuccess { _ ->
            called = true
        }

        assertFalse(called)
    }

    @Test
    fun `Result onError executes action on Error`() {
        var called = false
        var receivedMessage: String? = null

        val exception = Exception("test exception")
        Result.error(exception, "error message").onError { _, message ->
            called = true
            receivedMessage = message
        }

        assertTrue(called)
        assertEquals("error message", receivedMessage)
    }

    @Test
    fun `Result onError does NOT execute action on Success`() {
        var called = false

        Result.success("ok").onError { _, _ ->
            called = true
        }

        assertFalse(called)
    }

    @Test
    fun `Result onSuccess returns the same result for chaining`() {
        val original = Result.success(99)
        val returned = original.onSuccess { }

        assertSame(original, returned)
    }

    // =========================================================================
    // RESULT OF
    // =========================================================================

    @Test
    fun `resultOf wraps successful block in Success`() {
        val result = resultOf { 42 }

        assertTrue(result.isSuccess)
        assertEquals(42, result.getOrNull())
    }

    @Test
    fun `resultOf wraps thrown exception in Error`() {
        val result = resultOf<Int> { throw RuntimeException("oops") }

        assertTrue(result.isError)
        assertTrue(result.exceptionOrNull() is RuntimeException)
    }

    @Test
    fun `resultOf captures exception message`() {
        val result = resultOf<String> { error("something went wrong") }

        assertTrue(result.isError)
        val error = result as Result.Error
        assertEquals("something went wrong", error.exception.message)
    }

    @Test
    fun `resultOf with null return value succeeds`() {
        val result = resultOf<String?> { null }

        assertTrue(result.isSuccess)
        assertNull(result.getOrNull())
    }

    // =========================================================================
    // CHAINED OPERATIONS
    // =========================================================================

    @Test
    fun `Result can chain multiple operations successfully`() {
        val result = Result.success("  hello world  ")
            .map { it.trim() }
            .map { it.uppercase() }
            .map { it.replace(" ", "_") }

        assertEquals("HELLO_WORLD", result.getOrNull())
    }

    @Test
    fun `Result stops chain at first error`() {
        val result: Result<String> = Result.error(Exception("initial error"))
        var step2Called = false
        var step3Called = false

        result
            .map {
                step2Called = true
                it.trim()
            }
            .map {
                step3Called = true
                it.uppercase()
            }

        assertFalse(step2Called)
        assertFalse(step3Called)
    }

    @Test
    fun `exceptionOrNull returns null for Success`() {
        val result = Result.success("data")
        assertNull(result.exceptionOrNull())
    }

    @Test
    fun `getOrNull returns null for Error`() {
        val result: Result<String> = Result.error(Exception("err"))
        assertNull(result.getOrNull())
    }
}
