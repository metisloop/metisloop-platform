package metisloop.shared.lib.app

import io.grpc.Channel
import io.grpc.CompressorRegistry
import io.grpc.DecompressorRegistry
import io.grpc.ManagedChannel
import io.grpc.stub.AbstractStub
import io.grpc.stub.MetadataUtils.newAttachHeadersInterceptor
import io.vertx.core.MultiMap
import io.vertx.core.Vertx
import io.vertx.grpc.VertxChannelBuilder
import io.vertx.kotlin.coroutines.coAwait
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import metisloop.shared.lib.SharedConst.AuthHeader
import metisloop.shared.lib.SharedConst.BusHeader
import org.slf4j.LoggerFactory

abstract class AppClient(private val vertx: Vertx) : AutoCloseable {

    private val logger = LoggerFactory.getLogger(this::class.java)

    private lateinit var channel: ManagedChannel

    fun <T : AbstractStub<*>> withHeaders(stub: T, busHeaders: MultiMap): T {
        val userId = busHeaders[BusHeader.USER_ID]!!
        @Suppress("UNCHECKED_CAST")
        return stub.withInterceptors(
            newAttachHeadersInterceptor(createMetadata(AuthHeader.SERVICE_USER_ID, userId))
        ) as T
    }

    fun createChannel(host: String, port: Int): Channel {

        var usePlainText = false
        channel =
            VertxChannelBuilder.forAddress(vertx, host, port)
                .apply {
                    if (port != 443) {
                        usePlainText = true
                        usePlaintext()
                    }
                    compressorRegistry(CompressorRegistry.getDefaultInstance())
                    decompressorRegistry(DecompressorRegistry.getDefaultInstance())
                }
                .build()

        logger.info("Connecting to $host with port $port with usePlainText=$usePlainText")
        return channel
    }

    fun createMetadata(key: String, value: String) =
        io.grpc.Metadata().apply {
            val key = io.grpc.Metadata.Key.of(key, io.grpc.Metadata.ASCII_STRING_MARSHALLER)
            put(key, value)
        }

    data class RetryConfig(val retries: Int, val delayMillis: Long) {
        companion object {
            val NO_RETRY = RetryConfig(retries = 1, delayMillis = 0) // retries disabled
            val DEFAULT_RETRY = RetryConfig(retries = 3, delayMillis = 250) // default retry config
        }
    }

    fun <T> withBlockingRetry(config: RetryConfig = RetryConfig.DEFAULT_RETRY, block: () -> T): T {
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

    override fun close() {
        runBlocking {
            channel.shutdown()
            channel.awaitTermination(500, TimeUnit.MILLISECONDS)
            vertx.close().coAwait()
        }
    }
}
