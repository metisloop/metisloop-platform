package metisloop.shared.lib.patterns

import io.vertx.core.eventbus.DeliveryOptions
import io.vertx.core.eventbus.EventBus
import io.vertx.core.eventbus.MessageConsumer
import io.vertx.core.eventbus.ReplyException
import io.vertx.kotlin.coroutines.coAwait
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import metisloop.shared.lib.createUUID
import metisloop.shared.lib.verticle.alertSlack
import org.slf4j.Logger
import org.slf4j.LoggerFactory

val logger: Logger = LoggerFactory.getLogger("VertxPatterns")
const val ERROR_MESSAGE = "Internal server error"

const val STREAM_REPLY_ADDRESS = "stream-reply-address"

inline fun <REQ, reified RES> streamSafely(
    eventBus: EventBus,
    targetAddress: String,
    request: REQ,
): Flow<RES> {
    return callbackFlow {
        val streamAddress = createUUID()
        val consumer: MessageConsumer<RES> =
            eventBus.consumer(streamAddress) { message -> trySend(message.body()) }
        // Send the request to trigger event streaming for this session
        val deliveryOption = DeliveryOptions().addHeader(STREAM_REPLY_ADDRESS, streamAddress)
        eventBus.send(targetAddress, request, deliveryOption)
        awaitClose { consumer.unregister() }
    }
}

suspend inline fun <REQ, reified RES> sendAndReceiveSafely(
    eventBus: EventBus,
    address: String,
    request: REQ,
    onError: (String) -> RES,
    timeout: Duration = 30.seconds,
): RES {
    return try {
        val options = DeliveryOptions().setSendTimeout(timeout.inWholeMilliseconds)
        val response = eventBus.request<Any>(address, request, options).coAwait().body()

        when (response) {
            is RES -> response
            is ReplyException -> {
                val message = "Request error: ${response.message}"
                logger.error(message)
                alertSlack(eventBus, message)
                onError(ERROR_MESSAGE)
            }
            else -> {
                val message = "Unexpected response type: ${response::class.java.simpleName}"
                logger.error(message)
                alertSlack(eventBus, message)
                onError(ERROR_MESSAGE)
            }
        }
    } catch (e: Exception) {
        val errorMsg =
            "[${request!!::class.java.simpleName}] Service execution failed: ${e.message}"
        logger.error(errorMsg, e)
        alertSlack(eventBus, errorMsg)
        onError(ERROR_MESSAGE)
    }
}
