package metisloop.shared.lib.app

import com.google.protobuf.GeneratedMessage
import io.grpc.BindableService
import io.grpc.ServerInterceptor
import io.vertx.core.Verticle
import io.vertx.core.Vertx
import io.vertx.core.buffer.Buffer
import io.vertx.core.eventbus.MessageCodec
import io.vertx.core.json.JsonObject
import kotlinx.coroutines.runBlocking
import metisloop.shared.lib.service.MetricsInterceptor
import metisloop.shared.lib.verticle.GrpcServer
import metisloop.shared.lib.verticle.VerticleDeployer
import org.slf4j.LoggerFactory

class AppBuilder private constructor(private val vertx: Vertx, val defaultConfig: JsonObject) {
    private val logger = LoggerFactory.getLogger(this::class.java)

    val verticleDeployer = VerticleDeployer(vertx, defaultConfig)

    private val grpcServices = mutableListOf<BindableService>()
    private val grpcInterceptors = mutableListOf<ServerInterceptor>()

    companion object {
        fun from(vertx: Vertx, jsonConfig: JsonObject) = AppBuilder(vertx, jsonConfig)
    }

    inline fun <reified T : Verticle> addEventLoop(instances: Int = 1, noinline factory: () -> T) =
        apply {
            verticleDeployer.addEventLoop(instances, defaultConfig, factory)
        }

    inline fun <reified T : Verticle> addWorker(instances: Int = 1, noinline factory: () -> T) =
        apply {
            verticleDeployer.addWorker(instances, defaultConfig, factory)
        }

    fun addGrpcService(service: BindableService) = apply { grpcServices += service }

    fun addGrpcInterceptor(interceptor: ServerInterceptor) = apply {
        grpcInterceptors += interceptor
    }

    fun start() = runBlocking {
        logger.info("Registering Event Bus Codec")
        registerCodec()

        if (grpcServices.isNotEmpty()) {
            logger.info("Starting Grpc Server with ${grpcServices.size} services")
            grpcInterceptors += MetricsInterceptor()
            verticleDeployer.addEventLoop { GrpcServer(grpcServices, grpcInterceptors) }
        }

        logger.info("Deploying all verticles")
        verticleDeployer.deployAll()
    }

    private fun registerCodec() {
        val eventBus = vertx.eventBus()
        val passthroughCodec = PassThroughCodec<GeneratedMessage>()
        eventBus.registerCodec(passthroughCodec)
        eventBus.codecSelector { type ->
            if (GeneratedMessage::class.java.isAssignableFrom(type::class.java)) {
                passthroughCodec.name()
            } else {
                null
            }
        }
    }
}

private class PassThroughCodec<T : GeneratedMessage> : MessageCodec<T, T> {
    override fun encodeToWire(buffer: Buffer, s: T) {
        throw UnsupportedOperationException("PassThroughCodec is for local use only")
    }

    override fun decodeFromWire(pos: Int, buffer: Buffer): T {
        throw UnsupportedOperationException("PassThroughCodec is for local use only")
    }

    override fun transform(s: T): T = s // just return same object

    override fun name(): String = "PassThroughCodec"

    override fun systemCodecID(): Byte = -1
}
