package metisloop.shared.lib.patterns

import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import org.junit.jupiter.api.Test

class RetryPatternsTest {

    @Test
    fun `withRetries succeeds on first attempt`() {
        var attemptCount = 0

        val result =
            withRetries(maxAttempts = 3, shouldRetry = { true }) { attempt, _ ->
                attemptCount = attempt
                "success"
            }

        assertEquals("success", result)
        assertEquals(1, attemptCount)
    }

    @Test
    fun `withRetries retries on retryable exception and succeeds`() {
        var attemptCount = 0
        val failedAttempts = mutableListOf<Int>()

        val result =
            withRetries(
                maxAttempts = 3,
                shouldRetry = { it is IllegalStateException },
                onAttemptFailed = { attempt, _ -> failedAttempts.add(attempt) },
            ) { attempt, lastError ->
                attemptCount = attempt
                if (attempt < 2) {
                    throw IllegalStateException("Attempt $attempt failed")
                }
                "success on attempt $attempt with previous error: ${lastError?.message}"
            }

        assertEquals(2, attemptCount)
        assertEquals(listOf(1), failedAttempts)
        assertTrue(result.contains("success on attempt 2"))
        assertTrue(result.contains("Attempt 1 failed"))
    }

    @Test
    fun `withRetries fails after max attempts with retryable exception`() {
        var attemptCount = 0
        val failedAttempts = mutableListOf<Int>()

        val exception =
            assertFailsWith<IllegalStateException> {
                withRetries(
                    maxAttempts = 3,
                    shouldRetry = { it is IllegalStateException },
                    onAttemptFailed = { attempt, _ -> failedAttempts.add(attempt) },
                ) { attempt, _ ->
                    attemptCount = attempt
                    throw IllegalStateException("Always fails")
                }
            }

        assertEquals("Always fails", exception.message)
        assertEquals(3, attemptCount)
        assertEquals(listOf(1, 2, 3), failedAttempts)
    }

    @Test
    fun `withRetries does not retry on non-retryable exception`() {
        var attemptCount = 0

        val exception =
            assertFailsWith<IllegalArgumentException> {
                withRetries(maxAttempts = 3, shouldRetry = { it is IllegalStateException }) {
                    attempt,
                    _ ->
                    attemptCount = attempt
                    throw IllegalArgumentException("Non-retryable error")
                }
            }

        assertEquals("Non-retryable error", exception.message)
        assertEquals(1, attemptCount)
    }

    @Test
    fun `withRetries passes last error to operation`() {
        val errors = mutableListOf<String?>()

        withRetries(maxAttempts = 3, shouldRetry = { it is IllegalStateException }) {
            attempt,
            lastError ->
            errors.add(lastError?.message)
            if (attempt < 3) {
                throw IllegalStateException("Error $attempt")
            }
            "success"
        }

        assertEquals(3, errors.size)
        assertEquals(null, errors[0]) // First attempt has no previous error
        assertEquals("Error 1", errors[1]) // Second attempt has error from first
        assertEquals("Error 2", errors[2]) // Third attempt has error from second
    }

    @Test
    fun `withRetries invokes onAttemptFailed callback correctly`() {
        val callbackData = mutableListOf<Pair<Int, String>>()

        assertFailsWith<RuntimeException> {
            withRetries(
                maxAttempts = 3,
                shouldRetry = { it is RuntimeException },
                onAttemptFailed = { attempt, error ->
                    callbackData.add(Pair(attempt, error.message ?: ""))
                },
            ) { attempt, _ ->
                throw RuntimeException("Fail $attempt")
            }
        }

        assertEquals(3, callbackData.size)
        assertEquals(Pair(1, "Fail 1"), callbackData[0])
        assertEquals(Pair(2, "Fail 2"), callbackData[1])
        assertEquals(Pair(3, "Fail 3"), callbackData[2])
    }
}
