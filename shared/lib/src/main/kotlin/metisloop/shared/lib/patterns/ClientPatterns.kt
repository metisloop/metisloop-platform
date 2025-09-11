package metisloop.shared.lib.patterns

data class RetryConfig(val retries: Int, val delayMillis: Long) {
    companion object {
        val NO_RETRY = RetryConfig(retries = 1, delayMillis = 0) // retries disabled
        val DEFAULT_RETRY = RetryConfig(retries = 5, delayMillis = 1000) // default retry config
    }
}

fun <T> withBlockingRetry(config: RetryConfig = RetryConfig.NO_RETRY, block: () -> T): T {
    var lastError: Throwable? = null

    for (attempt in 0 until config.retries) {
        try {
            return block()
        } catch (e: Exception) {
            lastError = e
        }

        if (attempt < config.retries - 1) {
            Thread.sleep(config.delayMillis * (attempt + 1)) // exponential backoff-ish
        }
    }

    throw lastError!!
}
