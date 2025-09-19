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

abstract class AppClient(private val vertx: Vertx) : AutoCloseable {

    private lateinit var channel: ManagedChannel

    fun <T : AbstractStub<*>> withHeaders(stub: T, busHeaders: MultiMap): T {
        val userId = busHeaders[BusHeader.USER_ID]!!
        @Suppress("UNCHECKED_CAST")
        return stub.withInterceptors(
            newAttachHeadersInterceptor(createMetadata(AuthHeader.SERVICE_USER_ID, userId))
        ) as T
    }

    fun createChannel(host: String, port: Int): Channel {
        channel =
            VertxChannelBuilder.forAddress(vertx, host, port)
                .apply {
                    if (port != 443) {
                        usePlaintext()
                    }
                    compressorRegistry(CompressorRegistry.getDefaultInstance())
                    decompressorRegistry(DecompressorRegistry.getDefaultInstance())
                }
                .build()
        return channel
    }

    fun createMetadata(key: String, value: String) =
        io.grpc.Metadata().apply {
            val key = io.grpc.Metadata.Key.of(key, io.grpc.Metadata.ASCII_STRING_MARSHALLER)
            put(key, value)
        }

    override fun close() {
        runBlocking {
            channel.shutdown()
            channel.awaitTermination(500, TimeUnit.MILLISECONDS)
            vertx.close().coAwait()
        }
    }
}
