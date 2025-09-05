package metisloop.gateways.metis.app

import io.vertx.core.Vertx
import io.vertx.core.VertxOptions
import io.vertx.core.json.JsonObject
import metisloop.gateways.metis.MetisConst.Config.APP_CONFIG
import metisloop.gateways.metis.app.api.persona.PersonaReadVerticle
import metisloop.gateways.metis.app.api.persona.PersonaService
import metisloop.gateways.metis.app.api.persona.PersonaWriteVerticle
import metisloop.services.persona.api.PersonaServiceClient
import metisloop.shared.lib.app.App
import metisloop.shared.lib.app.AppBuilder
import metisloop.shared.lib.app.createEnvConfigStore
import metisloop.shared.lib.app.createFileConfigStore

class MetisGatewayApp(vertxOptions: VertxOptions = VertxOptions()) : App(vertxOptions) {

    override fun buildApp(builder: AppBuilder, vertx: Vertx, cfg: JsonObject) {
        val personaClient = PersonaServiceClient(vertx, cfg)
        builder.apply {
            addWorker { PersonaReadVerticle(personaClient) }
            addWorker { PersonaWriteVerticle(personaClient) }

            addGrpcService(PersonaService(vertx.eventBus()))
        }
    }
}

fun main() {
    val options: VertxOptions = VertxOptions().setEventLoopPoolSize(5).setWorkerPoolSize(10)
    val adapter = MetisGatewayApp(options)
    adapter.start(createEnvConfigStore(), createFileConfigStore(APP_CONFIG))
}
