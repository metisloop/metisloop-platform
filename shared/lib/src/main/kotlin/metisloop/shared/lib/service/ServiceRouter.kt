package metisloop.shared.lib.service

import io.vertx.core.Vertx
import io.vertx.core.eventbus.DeliveryOptions
import io.vertx.core.eventbus.EventBus
import io.vertx.core.eventbus.MessageConsumer
import io.vertx.kotlin.coroutines.coAwait
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import metisloop.shared.api.ResponseStatus
import metisloop.shared.lib.ResponseStatusError
import metisloop.shared.lib.SharedConst.AuthHeader
import metisloop.shared.lib.SharedConst.BusHeader
import metisloop.shared.lib.createUUID
import metisloop.shared.lib.ext.internalErrorStatus
import metisloop.shared.lib.ext.unauthenticatedStatus
import metisloop.shared.lib.unsubscribeStream
import metisloop.shared.lib.verticle.alertSlack
import org.slf4j.Logger
import org.slf4j.LoggerFactory

class ServiceRouter(vertx: Vertx) {

    val eventBus: EventBus = vertx.eventBus()
    val logger: Logger = LoggerFactory.getLogger(this::class.java)

    inline fun <REQ, reified RES> authStream(targetAddress: String, request: REQ): Flow<RES> {
        val authUserId =
            AuthInterceptor.GrpcContext.userId()
                ?: return flow { throw IllegalStateException("Missing user id in header") }

        val header = mapOf(BusHeader.USER_ID to authUserId)

        return stream(targetAddress = targetAddress, request = request, headers = header)
    }

    inline fun <REQ, reified RES> stream(
        targetAddress: String,
        request: REQ,
        headers: Map<String, String> = emptyMap(),
    ): Flow<RES> {
        return callbackFlow {
                val streamAddress = createUUID()
                logger.info("Creating stream consumer for $streamAddress")

                val consumer: MessageConsumer<RES> =
                    eventBus.consumer(streamAddress) { message ->
                        var retryCount = 0
                        val maxRetries = 3
                        var success = false

                        while (!success && retryCount <= maxRetries) {
                            val result = trySend(message.body())
                            if (result.isSuccess) {
                                success = true
                            } else {
                                retryCount++
                                logger.warn(
                                    "trySend failed for stream $streamAddress, attempt $retryCount/$maxRetries"
                                )
                                if (retryCount <= maxRetries) {
                                    runBlocking { delay(10) } // Small delay before retry
                                }
                            }
                        }

                        if (!success) {
                            logger.error(
                                "Failed to send message to stream $streamAddress after $maxRetries retries"
                            )
                        }
                    }

                val deliveryOption =
                    DeliveryOptions().apply {
                        addHeader(BusHeader.STREAM_REPLY_ADDRESS, streamAddress)
                        headers.forEach { addHeader(it.key, it.value) }
                    }
                eventBus.send(targetAddress, request, deliveryOption)

                awaitClose {
                    logger.info("Unregistering consumer for $streamAddress")
                    consumer.unregister().onComplete { ar ->
                        if (ar.succeeded()) {
                            eventBus.publish(
                                targetAddress,
                                unsubscribeStream { this.streamAddress = streamAddress },
                            )
                            logger.info("Unregistered consumer for $streamAddress")
                        } else {
                            logger.warn(
                                "Failed to unregister consumer for $streamAddress",
                                ar.cause(),
                            )
                        }
                    }
                }
            }
            .buffer(capacity = 1000)
    }

    suspend inline fun <REQ, reified RES> request(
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

            when (
                val response = eventBus.request<Any>(address, request, options).coAwait().body()
            ) {
                is RES -> response
                is ResponseStatusError -> onError(response.status)
                else -> {
                    val message = "Unexpected response type: ${response::class.java.simpleName}"
                    logger.error(message)
                    alertSlack(eventBus, message)
                    onError(internalErrorStatus())
                }
            }
        } catch (e: Exception) {
            val errorMsg =
                "[${request!!::class.java.simpleName}] Service execution failed: ${e.message}"
            logger.error(errorMsg, e)
            alertSlack(eventBus, errorMsg)
            onError(internalErrorStatus())
        }
    }

    suspend inline fun <REQ, reified RES> authRequest(
        address: String,
        request: REQ,
        onError: (ResponseStatus) -> RES,
        timeout: Duration = 30.seconds,
    ): RES {
        val authUserId =
            AuthInterceptor.GrpcContext.userId()
                ?: return onError(unauthenticatedStatus("missing user id in header"))

        val header = mutableMapOf(AuthHeader.SERVICE_USER_ID to authUserId)

        return request(
            address = address,
            request = request,
            onError = onError,
            timeout = timeout,
            headers = header,
        )
    }
}
