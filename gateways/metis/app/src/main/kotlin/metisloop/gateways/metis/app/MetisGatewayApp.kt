package metisloop.gateways.metis.app

import io.vertx.core.Vertx
import io.vertx.core.VertxOptions
import io.vertx.core.json.JsonObject
import metisloop.gateways.metis.app.MetisConst.Config.APP_CONFIG
import metisloop.gateways.metis.app.api.persona.CreatePersonaGateway
import metisloop.gateways.metis.app.api.persona.DeletePersonaGateway
import metisloop.gateways.metis.app.api.persona.GetPersonaGateway
import metisloop.gateways.metis.app.api.persona.ListPersonaGateway
import metisloop.gateways.metis.app.api.persona.PersonaGateway
import metisloop.gateways.metis.app.api.scenario.CreateScenarioGateway
import metisloop.gateways.metis.app.api.scenario.ListScenarioRunsGateway
import metisloop.gateways.metis.app.api.scenario.ListScenariosGateway
import metisloop.gateways.metis.app.api.scenario.RunScenarioGateway
import metisloop.gateways.metis.app.api.scenario.ScenarioGateway
import metisloop.gateways.metis.app.api.scenario.StreamScenarioRunGateway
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
            addWorker { GetPersonaGateway(context) }
            addWorker { ListPersonaGateway(context) }
            addWorker { CreatePersonaGateway(context) }
            addWorker { DeletePersonaGateway(context) }
            addWorker { ListScenariosGateway(context) }
            addWorker { ListScenarioRunsGateway(context) }
            addWorker { StreamScenarioRunGateway(context) }
            addWorker { CreateScenarioGateway(context) }
            addWorker { RunScenarioGateway(context) }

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
