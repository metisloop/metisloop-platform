package metisloop.gateways.metis.app

import io.vertx.core.Vertx
import io.vertx.core.VertxOptions
import io.vertx.core.json.JsonObject
import metisloop.gateways.metis.app.MetisConst.Config.APP_CONFIG
import metisloop.gateways.metis.app.api.account.AccountGateway
import metisloop.gateways.metis.app.api.account.GetOrganizationGateway
import metisloop.gateways.metis.app.api.account.GetUserGateway
import metisloop.gateways.metis.app.api.account.ListOrganizationUsersGateway
import metisloop.gateways.metis.app.api.account.LoginUserGateway
import metisloop.gateways.metis.app.api.account.UpdateOrganizationGateway
import metisloop.gateways.metis.app.api.account.UpdateUserGateway
import metisloop.gateways.metis.app.api.interview.AddPersonaGateway
import metisloop.gateways.metis.app.api.interview.CreateSessionGateway
import metisloop.gateways.metis.app.api.interview.GetSessionGateway
import metisloop.gateways.metis.app.api.interview.InterviewGateway
import metisloop.gateways.metis.app.api.interview.RemovePersonaGateway
import metisloop.gateways.metis.app.api.interview.SendMessageGateway
import metisloop.gateways.metis.app.api.interview.StreamSessionGateway
import metisloop.gateways.metis.app.api.persona.CreatePersonaGateway
import metisloop.gateways.metis.app.api.persona.GenerateAttributesGateway
import metisloop.gateways.metis.app.api.persona.GenerateSummaryGateway
import metisloop.gateways.metis.app.api.persona.GenerateWeightsGateway
import metisloop.gateways.metis.app.api.persona.GetPersonaGateway
import metisloop.gateways.metis.app.api.persona.ListPersonaGateway
import metisloop.gateways.metis.app.api.persona.PersonaGateway
import metisloop.gateways.metis.app.api.persona.UpdatePersonaGateway
import metisloop.gateways.metis.app.api.scenario.CreateScenarioGateway
import metisloop.gateways.metis.app.api.scenario.GetScenarioGateway
import metisloop.gateways.metis.app.api.scenario.GetScenarioRunGateway
import metisloop.gateways.metis.app.api.scenario.ListScenarioRunsGateway
import metisloop.gateways.metis.app.api.scenario.ListScenariosGateway
import metisloop.gateways.metis.app.api.scenario.PreviewObjectivesGateway
import metisloop.gateways.metis.app.api.scenario.RunScenarioGateway
import metisloop.gateways.metis.app.api.scenario.ScenarioGateway
import metisloop.gateways.metis.app.api.scenario.StreamScenarioRunGateway
import metisloop.services.account.api.AccountServiceClient
import metisloop.services.interview.api.InterviewServiceClient
import metisloop.services.persona.api.PersonaServiceClient
import metisloop.services.scenario.api.ScenarioServiceClient
import metisloop.shared.lib.app.App
import metisloop.shared.lib.app.AppBuilder
import metisloop.shared.lib.app.createEnvConfigStore
import metisloop.shared.lib.app.createFileConfigStore
import metisloop.shared.lib.service.GatewayAuthInterceptor
import metisloop.shared.lib.service.ServiceRouter

class MetisGatewayApp(vertxOptions: VertxOptions = VertxOptions()) : App(vertxOptions) {

    override fun buildApp(builder: AppBuilder, vertx: Vertx, cfg: JsonObject) {
        val accountClient = registerClient { AccountServiceClient(vertx, cfg) }
        val personaClient = registerClient { PersonaServiceClient(vertx, cfg) }
        val scenarioClient = registerClient { ScenarioServiceClient(vertx, cfg) }
        val interviewClient = registerClient { InterviewServiceClient(vertx, cfg) }

        val context = MetisContext(accountClient, personaClient, scenarioClient, interviewClient)

        builder.apply {
            addWorker { LoginUserGateway(context) }
            addWorker { GetUserGateway(context) }
            addWorker { UpdateUserGateway(context) }
            addWorker { GetOrganizationGateway(context) }
            addWorker { UpdateOrganizationGateway(context) }
            addWorker { ListOrganizationUsersGateway(context) }
            addWorker { GetPersonaGateway(context) }
            addWorker { ListPersonaGateway(context) }
            addWorker { CreatePersonaGateway(context) }
            addWorker { UpdatePersonaGateway(context) }
            addWorker { GenerateAttributesGateway(context) }
            addWorker { GenerateWeightsGateway(context) }
            addWorker { GenerateSummaryGateway(context) }
            addWorker { ListScenariosGateway(context) }
            addWorker { ListScenarioRunsGateway(context) }
            addWorker { GetScenarioRunGateway(context) }
            addWorker { StreamScenarioRunGateway(context) }
            addWorker { CreateScenarioGateway(context) }
            addWorker { RunScenarioGateway(context) }
            addWorker { GetScenarioGateway(context) }
            addWorker { PreviewObjectivesGateway(context) }
            addWorker { CreateSessionGateway(context) }
            addWorker { GetSessionGateway(context) }
            addWorker { AddPersonaGateway(context) }
            addWorker { RemovePersonaGateway(context) }
            addWorker { StreamSessionGateway(context) }
            addWorker { SendMessageGateway(context) }

            val ignoreMethod =
                listOf("metisloop.gateways.metis.api.account.AccountGateway/LoginUser")
            addGrpcInterceptor(GatewayAuthInterceptor(ignoreMethod))

            val router = ServiceRouter(vertx)
            addGrpcService(AccountGateway(router))
            addGrpcService(PersonaGateway(router))
            addGrpcService(ScenarioGateway(router))
            addGrpcService(InterviewGateway(router))
        }
    }
}

fun main() {
    MetisGatewayApp().start(createEnvConfigStore(), createFileConfigStore(APP_CONFIG))
}

data class MetisContext(
    val accountServiceClient: AccountServiceClient,
    val personaServiceClient: PersonaServiceClient,
    val scenarioServiceClient: ScenarioServiceClient,
    val interviewServiceClient: InterviewServiceClient,
)
