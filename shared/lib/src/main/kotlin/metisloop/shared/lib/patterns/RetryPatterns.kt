package metisloop.shared.lib.patterns

fun <T> withRetries(
    maxAttempts: Int = 3,
    shouldRetry: (Exception) -> Boolean,
    onAttemptFailed: (attempt: Int, error: Exception) -> Unit = { _, _ -> },
    operation: (attempt: Int, lastError: Exception?) -> T,
): T {
    var lastError: Exception? = null

    for (attempt in 1..maxAttempts) {
        try {
            return operation(attempt, lastError)
        } catch (e: Exception) {
            if (!shouldRetry(e)) {
                throw e // Non-retryable error - fail immediately
            }

            lastError = e
            onAttemptFailed(attempt, e)

            if (attempt == maxAttempts) {
                throw e // Final attempt failed
            }
            // Continue to next retry attempt
        }
    }

    // This should never be reached due to the throw in the loop
    throw lastError ?: IllegalStateException("Retry loop completed without result")
}
