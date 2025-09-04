package metisloop.shared.lib.verticle

import io.grpc.BindableService
import io.grpc.CompressorRegistry
import io.grpc.DecompressorRegistry
import io.grpc.ServerInterceptor
import io.grpc.protobuf.services.ProtoReflectionServiceV1
import io.vertx.core.Promise
import io.vertx.grpc.VertxServer
import io.vertx.grpc.VertxServerBuilder
import io.vertx.kotlin.coroutines.CoroutineVerticle
import kotlin.collections.forEach
import kotlin.jvm.java
import org.slf4j.LoggerFactory

class GrpcServerVerticle(
    val services: List<BindableService>,
    val interceptors: List<ServerInterceptor>,
) : CoroutineVerticle() {
    private val logger = LoggerFactory.getLogger(this::class.java)

    private var server: VertxServer? = null

    override suspend fun start() {
        val port = config.getJsonObject("grpc_server").getInteger("port")
        val serverBuilder =
            VertxServerBuilder.forPort(vertx, port)
                .compressorRegistry(CompressorRegistry.getDefaultInstance())
                .decompressorRegistry(DecompressorRegistry.getDefaultInstance())
        services.forEach { serverBuilder.addService(it) }
        interceptors.forEach { serverBuilder.intercept(it) }
        server = serverBuilder.addService(ProtoReflectionServiceV1.newInstance()).build()
        val promise = Promise.promise<Void>()
        server?.start(promise)
        promise.future().onComplete { result ->
            if (result.succeeded()) {
                logger.info("gRPC server started successfully on port $port")
            } else {
                logger.error("Failed to start gRPC server: ${result.cause()}")
            }
        }
    }

    override suspend fun stop() {
        server?.shutdown { _, failure ->
            if (failure == null) {
                logger.info("gRPC server stopped successfully")
            } else {
                logger.error("Failed to stop gRPC server: $failure")
            }
        }
    }
}
