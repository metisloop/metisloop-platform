package metisloop.shared.proto.client

import io.grpc.Channel
import io.grpc.CompressorRegistry
import io.grpc.DecompressorRegistry
import io.grpc.ManagedChannel
import io.vertx.core.Vertx
import io.vertx.grpc.VertxChannelBuilder
import io.vertx.kotlin.coroutines.coAwait
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import okio.Closeable

abstract class AppClient(private val vertx: Vertx) : Closeable {

    private lateinit var channel: ManagedChannel

    fun createChannel(host: String, port: Int): Channel {
        channel =
            VertxChannelBuilder.forAddress(vertx, host, port)
                .usePlaintext()
                .compressorRegistry(CompressorRegistry.getDefaultInstance())
                .decompressorRegistry(DecompressorRegistry.getDefaultInstance())
                .build()
        return channel
    }

    override fun close() {
        runBlocking {
            channel.shutdown()
            channel.awaitTermination(500, TimeUnit.MILLISECONDS)
            vertx.close().coAwait()
        }
    }
}
