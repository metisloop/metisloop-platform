package metisloop.shared.test

import com.google.protobuf.AbstractMessage
import io.vertx.core.DeploymentOptions
import io.vertx.core.Vertx
import io.vertx.junit5.VertxExtension
import io.vertx.junit5.VertxTestContext
import kotlin.time.Duration
import kotlin.time.DurationUnit
import metisloop.shared.lib.ext.get
import metisloop.shared.lib.verticle.BaseVerticle
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.TestInfo
import org.junit.jupiter.api.extension.ExtendWith

@Suppress("UNCHECKED_CAST")
@ExtendWith(VertxExtension::class)
abstract class VerticleTestCase {

    private lateinit var verticleAddress: String

    @BeforeEach
    fun deployVerticle(vertx: Vertx, testInfo: TestInfo, context: VertxTestContext) {
        val verticle = createVerticle(context)

        vertx.deployVerticle(verticle, DeploymentOptions()).get()
        verticleAddress = verticle.addresses().first()
        context.completeNow()
    }

    abstract fun createVerticle(context: VertxTestContext): BaseVerticle

    fun sendMessage(vertx: Vertx, message: AbstractMessage) =
        vertx.eventBus().send(verticleAddress, message)

    fun <T> sendAndReceiveMessage(vertx: Vertx, message: AbstractMessage): T {
        val reply = vertx.eventBus().request<T>(verticleAddress, message).get()
        return reply.body()
    }

    fun assertWithRetry(timeout: Duration, action: () -> Unit) {
        val startTime = System.currentTimeMillis()
        val timeoutMillis = timeout.toLong(DurationUnit.MILLISECONDS)
        var lastErrorMessage: String? = null
        while (System.currentTimeMillis() - startTime < timeoutMillis) {
            try {
                action()
                return // Exit if no exception is thrown
            } catch (e: AssertionError) {
                lastErrorMessage = e.message
                Thread.sleep(100)
            }
        }
        throw kotlin.IllegalStateException(
            "Action did not succeed within the timeout of $timeout : $lastErrorMessage"
        )
    }
}
