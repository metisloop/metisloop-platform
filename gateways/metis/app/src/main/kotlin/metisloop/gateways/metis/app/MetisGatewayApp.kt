package metisloop.gateways.metis.app

import io.vertx.core.Vertx
import io.vertx.core.VertxOptions
import io.vertx.core.json.JsonObject
import metisloop.gateways.metis.MetisConst.Config.APP_CONFIG
import metisloop.gateways.metis.app.api.persona.PersonaGateway
import metisloop.gateways.metis.app.api.persona.PersonaReadGateway
import metisloop.gateways.metis.app.api.persona.PersonaWriteGateway
import metisloop.gateways.metis.app.api.scenario.ScenarioGateway
import metisloop.gateways.metis.app.api.scenario.ScenarioReadGateway
import metisloop.gateways.metis.app.api.scenario.ScenarioWriteGateway
import metisloop.services.persona.api.PersonaServiceClient
import metisloop.services.scenario.api.ScenarioServiceClient
import metisloop.shared.lib.app.App
import metisloop.shared.lib.app.AppBuilder
import metisloop.shared.lib.app.createEnvConfigStore
import metisloop.shared.lib.app.createFileConfigStore

class MetisGatewayApp(vertxOptions: VertxOptions = VertxOptions()) : App(vertxOptions) {

    override fun buildApp(builder: AppBuilder, vertx: Vertx, cfg: JsonObject) {
        val personaClient = PersonaServiceClient(vertx, cfg)
        val scenarioClient = ScenarioServiceClient(vertx, cfg)
        builder.apply {
            addWorker { PersonaReadGateway(personaClient) }
            addWorker { PersonaWriteGateway(personaClient) }
            addWorker { ScenarioReadGateway(scenarioClient) }
            addWorker { ScenarioWriteGateway(scenarioClient) }

            addGrpcService(PersonaGateway(vertx.eventBus()))
            addGrpcService(ScenarioGateway(vertx.eventBus()))
        }
    }
}

fun main() {
    val options: VertxOptions = VertxOptions().setEventLoopPoolSize(5).setWorkerPoolSize(10)
    val adapter = MetisGatewayApp(options)
    adapter.start(createEnvConfigStore(), createFileConfigStore(APP_CONFIG))
}
