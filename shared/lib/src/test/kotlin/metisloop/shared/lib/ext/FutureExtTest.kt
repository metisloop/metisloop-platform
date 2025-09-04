package metisloop.shared.lib.ext

import io.vertx.core.Future
import java.util.concurrent.ExecutionException
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import org.junit.jupiter.api.Test

class FutureExtTest {

    @Test
    fun `get should return value from successful future`() {
        val expectedValue = "test-result"
        val future = Future.succeededFuture(expectedValue)

        val result = future.get()

        assertEquals(expectedValue, result)
    }

    @Test
    fun `get should throw exception from failed future`() {
        val expectedException = RuntimeException("Test failure")
        val future = Future.failedFuture<String>(expectedException)

        val thrownException = assertFailsWith<ExecutionException> { future.get() }

        assertEquals(expectedException, thrownException.cause)
    }
}
