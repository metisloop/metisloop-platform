package metisloop.gateways.metis.app

import io.vertx.core.Vertx
import io.vertx.core.VertxOptions
import io.vertx.core.json.JsonObject
import metisloop.gateways.metis.MetisConst.Config.APP_CONFIG
import metisloop.gateways.metis.app.persona.PersonaGateway
import metisloop.gateways.metis.app.persona.PersonaReadGateway
import metisloop.gateways.metis.app.persona.PersonaWriteGateway
import metisloop.gateways.metis.app.scenario.ScenarioGateway
import metisloop.gateways.metis.app.scenario.ScenarioReadGateway
import metisloop.gateways.metis.app.scenario.ScenarioWriteGateway
import metisloop.services.persona.api.PersonaServiceClient
import metisloop.services.scenario.api.ScenarioServiceClient
import metisloop.shared.lib.app.App
import metisloop.shared.lib.app.AppBuilder
import metisloop.shared.lib.app.createEnvConfigStore
import metisloop.shared.lib.app.createFileConfigStore

class MetisGatewayApp(vertxOptions: VertxOptions = VertxOptions()) : App(vertxOptions) {

    override fun buildApp(builder: AppBuilder, vertx: Vertx, cfg: JsonObject) {
        val personaClient = registerClient { PersonaServiceClient(vertx, cfg) }
        val scenarioClient = registerClient { ScenarioServiceClient(vertx, cfg) }

        val context = MetisContext(personaClient, scenarioClient)

        builder.apply {
            addWorker { PersonaReadGateway(context) }
            addWorker { PersonaWriteGateway(context) }
            addWorker { ScenarioReadGateway(context) }
            addWorker { ScenarioWriteGateway(context) }

            addGrpcService(PersonaGateway(vertx.eventBus()))
            addGrpcService(ScenarioGateway(vertx.eventBus()))
        }
    }
}

fun main() {
    MetisGatewayApp().start(createEnvConfigStore(), createFileConfigStore(APP_CONFIG))
}

data class MetisContext(
    val personaServiceClient: PersonaServiceClient,
    val scenarioServiceClient: ScenarioServiceClient,
)
