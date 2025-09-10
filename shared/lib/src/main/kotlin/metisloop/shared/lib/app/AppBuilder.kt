package metisloop.shared.lib.app

import io.grpc.BindableService
import io.grpc.ServerInterceptor
import io.vertx.core.Verticle
import io.vertx.core.Vertx
import io.vertx.core.json.JsonObject
import kotlinx.coroutines.runBlocking
import metisloop.shared.lib.grpc.ServiceMetricsInterceptor
import metisloop.shared.lib.verticle.GrpcServerVerticle
import metisloop.shared.lib.verticle.VerticleManager
import org.slf4j.LoggerFactory

class AppBuilder private constructor(private val vertx: Vertx, val defaultConfig: JsonObject) {
    private val logger = LoggerFactory.getLogger(this::class.java)

    val verticleManager = VerticleManager(vertx, defaultConfig)

    private val grpcServices = mutableListOf<BindableService>()
    private val grpcInterceptors = mutableListOf<ServerInterceptor>()

    companion object {
        fun from(vertx: Vertx, jsonConfig: JsonObject) = AppBuilder(vertx, jsonConfig)
    }

    inline fun <reified T : Verticle> addEventLoop(instances: Int = 1, noinline factory: () -> T) =
        apply {
            verticleManager.addEventLoop(instances, defaultConfig, factory)
        }

    inline fun <reified T : Verticle> addWorker(instances: Int = 1, noinline factory: () -> T) =
        apply {
            verticleManager.addWorker(instances, defaultConfig, factory)
        }

    fun addGrpcService(service: BindableService) = apply { grpcServices += service }

    fun addGrpcInterceptor(interceptor: ServerInterceptor) = apply {
        grpcInterceptors += interceptor
    }

    fun start() = runBlocking {
        if (grpcServices.isNotEmpty()) {
            grpcInterceptors += ServiceMetricsInterceptor()
            verticleManager.addEventLoop { GrpcServerVerticle(grpcServices, grpcInterceptors) }
        }
        verticleManager.deployAll()
    }
}
