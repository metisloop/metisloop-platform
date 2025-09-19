package metisloop.shared.lib.patterns

import io.vertx.core.eventbus.DeliveryOptions
import io.vertx.core.eventbus.EventBus
import io.vertx.core.eventbus.MessageConsumer
import io.vertx.kotlin.coroutines.coAwait
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import metisloop.shared.api.ResponseStatus
import metisloop.shared.lib.ResponseStatusError
import metisloop.shared.lib.SharedConst
import metisloop.shared.lib.SharedConst.BusHeader
import metisloop.shared.lib.createUUID
import metisloop.shared.lib.ext.internalErrorStatus
import metisloop.shared.lib.ext.unauthenticatedStatus
import metisloop.shared.lib.service.AuthInterceptor
import metisloop.shared.lib.unsubscribeStream
import metisloop.shared.lib.verticle.alertSlack
import org.slf4j.Logger
import org.slf4j.LoggerFactory

val busLogger: Logger = LoggerFactory.getLogger("BusPatterns")

inline fun <REQ, reified RES> serviceStreamSafely(
    eventBus: EventBus,
    targetAddress: String,
    request: REQ,
): Flow<RES> {
    return callbackFlow {
        val streamAddress = createUUID()
        busLogger.info("CREATING STREAM CONSUMER FOR : $streamAddress")
        val consumer: MessageConsumer<RES> =
            eventBus.consumer(streamAddress) { message -> trySend(message.body()) }
        // Send the request to trigger event streaming for this session
        val deliveryOption =
            DeliveryOptions().addHeader(BusHeader.STREAM_REPLY_ADDRESS, streamAddress)
        eventBus.send(targetAddress, request, deliveryOption)

        awaitClose {
            busLogger.info("Unregistering consumer for $streamAddress")
            consumer.unregister().onComplete { ar ->
                if (ar.succeeded()) {
                    eventBus.publish(
                        targetAddress,
                        unsubscribeStream { this.streamAddress = streamAddress },
                    )
                    busLogger.info("Unregistered consumer for $streamAddress")
                } else {
                    busLogger.warn("Failed to unregister consumer for $streamAddress", ar.cause())
                }
            }
        }
    }
}

suspend inline fun <REQ, reified RES> sendAndReceive(
    eventBus: EventBus,
    address: String,
    request: REQ,
    onError: (ResponseStatus) -> RES,
    timeout: Duration = 30.seconds,
    headers: Map<String, String> = emptyMap(),
): RES {
    return try {
        val options =
            DeliveryOptions().apply {
                setSendTimeout(timeout.inWholeMilliseconds)
                headers.forEach { addHeader(it.key, it.value) }
            }
        when (val response = eventBus.request<Any>(address, request, options).coAwait().body()) {
            is RES -> response
            is ResponseStatusError -> {
                onError(response.status)
            }
            else -> {
                val message = "Unexpected response type: ${response::class.java.simpleName}"
                busLogger.error(message)
                alertSlack(eventBus, message)
                onError(internalErrorStatus())
            }
        }
    } catch (e: Exception) {
        val errorMsg =
            "[${request!!::class.java.simpleName}] Service execution failed: ${e.message}"
        busLogger.error(errorMsg, e)
        alertSlack(eventBus, errorMsg)
        onError(internalErrorStatus())
    }
}

suspend inline fun <REQ, reified RES> authSendAndReceive(
    eventBus: EventBus,
    address: String,
    request: REQ,
    onError: (ResponseStatus) -> RES,
    timeout: Duration = 30.seconds,
): RES {
    val authUserId =
        AuthInterceptor.GrpcContext.userId()
            ?: return onError(unauthenticatedStatus("missing user id in header"))
    val header = mutableMapOf(SharedConst.AuthHeader.SERVICE_USER_ID to authUserId)

    return sendAndReceive(
        eventBus = eventBus,
        address = address,
        request = request,
        onError = onError,
        timeout = timeout,
        headers = header,
    )
}
