package metisloop.shared.api.client

import io.grpc.Channel
import io.grpc.CompressorRegistry
import io.grpc.DecompressorRegistry
import io.grpc.ManagedChannel
import io.vertx.core.Vertx
import io.vertx.grpc.VertxChannelBuilder

abstract class AppClient(private val vertx: Vertx) {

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

    fun stop() {
        channel.shutdownNow()
        vertx.close()
    }
}
