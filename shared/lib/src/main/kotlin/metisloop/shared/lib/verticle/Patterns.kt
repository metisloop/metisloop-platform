package metisloop.shared.lib.verticle

import io.grpc.stub.ClientCallStreamObserver
import io.grpc.stub.ClientResponseObserver
import io.grpc.stub.StreamObserver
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
import org.slf4j.Logger
import org.slf4j.LoggerFactory

val logger: Logger = LoggerFactory.getLogger("sendAndReceiveSafely")
const val ERROR_MESSAGE = "Internal server error"

inline fun <REQ, RES> observeSafely(
    noinline onNext: (RES) -> Unit = { println("Received event: $it") },
    noinline onError: (t: Throwable) -> Unit = { println("Stream error: ${it.message}") },
    noinline onComplete: () -> Unit = { println("Stream completed") },
): CancellableObserver<REQ, RES> {
    return CancellableObserver(
        onNext = onNext,
        onError = onError,
        onComplete = onComplete,
    )
}

class CancellableObserver<REQ, RES>(
    private val onNext: (RES) -> Unit,
    private val onError: (Throwable) -> Unit,
    private val onComplete: () -> Unit,
) : ClientResponseObserver<REQ, RES> {

    private var requestStream: ClientCallStreamObserver<REQ>? = null

    override fun beforeStart(requestStream: ClientCallStreamObserver<REQ>) {
        this.requestStream = requestStream
    }

    override fun onNext(value: RES) {
        this.onNext.invoke(value)
    }
    
    override fun onError(t: Throwable) {
        this.onError.invoke(t)
    }
    
    override fun onCompleted() {
        this.onComplete.invoke()
    }

    fun cancel(reason: String = "Client cancelled") {
        requestStream?.cancel(reason, null)
    }
}

inline fun <REQ, reified RES> streamSafely(
    eventBus: EventBus,
    targetAddress: String,
    streamAddress: String,
    request: REQ,
): Flow<RES> {
    return callbackFlow {
        val consumer: MessageConsumer<RES> =
            eventBus.consumer(streamAddress) { message -> trySend(message.body()) }

        // Send the request to trigger event streaming for this session
        eventBus.send(targetAddress, request)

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
