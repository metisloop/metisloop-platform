package metisloop.test.shared

import com.clerk.backend_api.Clerk
import io.vertx.config.ConfigRetriever
import io.vertx.config.ConfigRetrieverOptions
import io.vertx.config.ConfigStoreOptions
import io.vertx.core.Vertx
import io.vertx.core.VertxOptions
import io.vertx.core.json.JsonObject
import java.io.Closeable
import java.lang.AutoCloseable
import kotlinx.coroutines.runBlocking
import metisloop.gateways.metis.api.MetisGatewayClient
import metisloop.gateways.metis.app.MetisGatewayApp
import metisloop.services.account.api.AccountServiceClient
import metisloop.services.account.app.AccountConst
import metisloop.services.account.app.AccountServiceApp
import metisloop.services.browseragent.api.AgentEventKt.agentRunCompleted
import metisloop.services.browseragent.api.client.BrowserAgentServiceClient
import metisloop.services.flow.api.client.FlowServiceClient
import metisloop.services.flow.app.FlowConst
import metisloop.services.flow.app.FlowServiceApp
import metisloop.services.interview.api.InterviewServiceClient
import metisloop.services.interview.app.InterviewConst
import metisloop.services.interview.app.InterviewServiceApp
import metisloop.services.model.api.SubmitGenerationResponseKt.chatResponse
import metisloop.services.model.api.client.ModelServiceClient
import metisloop.services.model.app.ModelServiceApp
import metisloop.services.model.app.ModelServiceConst
import metisloop.services.persona.api.PersonaServiceClient
import metisloop.services.persona.app.PersonaConst
import metisloop.services.persona.app.PersonaServiceApp
import metisloop.services.scenario.api.ScenarioServiceClient
import metisloop.services.scenario.app.ScenarioConst
import metisloop.services.scenario.app.ScenarioServiceApp
import metisloop.shared.lib.app.createDotEnvConfigStore
import metisloop.shared.lib.app.createFileConfigStore
import metisloop.shared.lib.app.createJsonConfigStore
import metisloop.shared.tools.server.DbServer
import metisloop.test.shared.servers.ChatGenerator
import metisloop.test.shared.servers.FailingStreamGenerator
import metisloop.test.shared.servers.MockBrowserAgentServer
import metisloop.test.shared.servers.MockModelServer
import metisloop.test.shared.servers.RunResultGenerator
import org.slf4j.Logger
import org.slf4j.LoggerFactory

const val METIS_GATEWAY_PORT = 8085
const val ACCOUNT_SERVICE_PORT = 8087
const val PERSONA_SERVICE_PORT = 8080
const val FLOW_SERVICE_PORT = 8090
const val MODEL_SERVICE_PORT = 8095
const val SCENARIO_SERVICE_PORT = 8100
const val BROWSER_AGENT_SERVICE_PORT = 8110
const val INTERVIEW_SERVICE_PORT = 8115

class TestHarness : Closeable {

    val logger: Logger = LoggerFactory.getLogger(this::class.java)

    private val startedApps = mutableListOf<AutoCloseable>()
    private val createdClients = mutableListOf<AutoCloseable>()
    private var dbServer: DbServer? = null

    data class DatabaseCredentials(
        val dbName: String,
        val host: String,
        val port: Int,
        val user: String,
        val password: String,
    )

    fun startDatabase(): DatabaseCredentials {
        dbServer = DbServer().start()
        return DatabaseCredentials(
            dbServer!!.dbName(),
            dbServer!!.host(),
            dbServer!!.port(),
            dbServer!!.username(),
            dbServer!!.password(),
        )
    }

    fun startMockModelService(
        port: Int = MODEL_SERVICE_PORT,
        chatGenerator: ChatGenerator = { chatResponse {} },
    ) = MockModelServer(port, chatGenerator).also { startedApps.add(it) }.apply { start() }

    fun startMockBrowserAgentService(
        port: Int = BROWSER_AGENT_SERVICE_PORT,
        runResultGenerator: RunResultGenerator = {
            agentRunCompleted { this.taskCompleted = true }
        },
        failingStreamBehavior: FailingStreamGenerator? = null,
    ) =
        MockBrowserAgentServer(port, runResultGenerator, failingStreamBehavior)
            .also { startedApps.add(it) }
            .apply { start() }

    fun startMockBrowserAgentServiceWithFailingStream(
        port: Int = BROWSER_AGENT_SERVICE_PORT,
        runResultGenerator: RunResultGenerator = { agentRunCompleted { this.taskCompleted = true } },
    ) = startMockBrowserAgentService(port, runResultGenerator, { /* simulate failure */ })

    fun startModelService(
        port: Int = MODEL_SERVICE_PORT,
        vararg additionalStores: ConfigStoreOptions,
    ) =
        ModelServiceApp()
            .also { startedApps.add(it) }
            .start(
                createDotEnvConfigStore(),
                createFileConfigStore(ModelServiceConst.Config.APP_CONFIG),
                createJsonConfigStore("""{ "grpc_server": {"port": $port }}"""),
                serviceConfigStore(),
                *additionalStores,
            )

    fun startFlowService(
        port: Int = FLOW_SERVICE_PORT,
        vararg additionalStores: ConfigStoreOptions,
    ) =
        FlowServiceApp()
            .also { startedApps.add(it) }
            .start(
                createDotEnvConfigStore(),
                createFileConfigStore(FlowConst.Config.APP_CONFIG),
                createJsonConfigStore("""{ "grpc_server": {"port": $port }}"""),
                serviceConfigStore(),
                *additionalStores,
            )

    fun startAccountService(
        port: Int = ACCOUNT_SERVICE_PORT,
        mockClerk: Clerk? = null,
        vararg additionalStores: ConfigStoreOptions,
    ): AccountServiceApp {
        val app = AccountServiceApp()
        if (mockClerk != null) {
            app.clerkFactory = { mockClerk }
        }
        return app.also { startedApps.add(it) }
            .also {
                it.start(
                    createDotEnvConfigStore(),
                    createFileConfigStore(AccountConst.Config.APP_CONFIG),
                    createJsonConfigStore("""{ "grpc_server": {"port": $port }}"""),
                    serviceConfigStore(),
                    *additionalStores,
                )
            }
    }

    fun startPersonaService(
        port: Int = PERSONA_SERVICE_PORT,
        vararg additionalStores: ConfigStoreOptions,
    ) =
        PersonaServiceApp()
            .also { startedApps.add(it) }
            .start(
                createDotEnvConfigStore(),
                createFileConfigStore(PersonaConst.Config.APP_CONFIG),
                createJsonConfigStore("""{ "grpc_server": {"port": $port }}"""),
                serviceConfigStore(),
                *additionalStores,
            )

    fun startScenarioService(
        port: Int = SCENARIO_SERVICE_PORT,
        vararg additionalStores: ConfigStoreOptions,
    ) =
        ScenarioServiceApp()
            .also { startedApps.add(it) }
            .start(
                createDotEnvConfigStore(),
                createFileConfigStore(ScenarioConst.Config.APP_CONFIG),
                createJsonConfigStore("""{ "grpc_server": {"port": $port }}"""),
                serviceConfigStore(),
                *additionalStores,
            )

    fun startInterviewService(
        port: Int = INTERVIEW_SERVICE_PORT,
        vararg additionalStores: ConfigStoreOptions,
    ) =
        InterviewServiceApp()
            .also { startedApps.add(it) }
            .start(
                createDotEnvConfigStore(),
                createFileConfigStore(InterviewConst.Config.APP_CONFIG),
                createJsonConfigStore("""{ "grpc_server": {"port": $port }}"""),
                serviceConfigStore(),
                *additionalStores,
            )

    fun startMetisGateway(port: Int = METIS_GATEWAY_PORT) =
        MetisGatewayApp()
            .also { startedApps.add(it) }
            .start(
                createDotEnvConfigStore(),
                createFileConfigStore(PersonaConst.Config.APP_CONFIG),
                createJsonConfigStore("""{ "grpc_server": {"port": $port }}"""),
                serviceConfigStore(),
            )

    fun createAccountServiceClient(port: Int = ACCOUNT_SERVICE_PORT): AccountServiceClient {
        val (vertx, config) = setupClientVertx(serviceConfigStore("services", "account", port))
        return AccountServiceClient(vertx, config).also { createdClients.add(it) }
    }

    fun createBrowserAgentServiceClient(
        port: Int = BROWSER_AGENT_SERVICE_PORT
    ): BrowserAgentServiceClient {
        val (vertx, config) = setupClientVertx(serviceConfigStore("services", "browseragent", port))
        return BrowserAgentServiceClient(vertx, config).also { createdClients.add(it) }
    }

    fun createModelServiceClient(port: Int = MODEL_SERVICE_PORT): ModelServiceClient {
        val (vertx, config) = setupClientVertx(serviceConfigStore("services", "model", port))
        return ModelServiceClient(vertx, config).also { createdClients.add(it) }
    }

    fun createPersonaServiceClient(port: Int = PERSONA_SERVICE_PORT): PersonaServiceClient {
        val (vertx, config) = setupClientVertx(serviceConfigStore("services", "persona", port))
        return PersonaServiceClient(vertx, config).also { createdClients.add(it) }
    }

    fun createFlowServiceClient(port: Int = FLOW_SERVICE_PORT): FlowServiceClient {
        val (vertx, config) = setupClientVertx(serviceConfigStore("services", "flow", port))
        return FlowServiceClient(vertx, config).also { createdClients.add(it) }
    }

    fun createScenarioServiceClient(port: Int = SCENARIO_SERVICE_PORT): ScenarioServiceClient {
        val (vertx, config) = setupClientVertx(serviceConfigStore("services", "scenario", port))
        return ScenarioServiceClient(vertx, config).also { createdClients.add(it) }
    }

    fun createInterviewServiceClient(port: Int = INTERVIEW_SERVICE_PORT): InterviewServiceClient {
        val (vertx, config) = setupClientVertx(serviceConfigStore("services", "interview", port))
        return InterviewServiceClient(vertx, config).also { createdClients.add(it) }
    }

    fun createMetisGatewayClient(
        host: String = "localhost",
        port: Int = METIS_GATEWAY_PORT,
    ): MetisGatewayClient {
        val (vertx, config) = setupClientVertx(serviceConfigStore("gateways", "metis", port, host))
        return MetisGatewayClient(vertx, config).also { createdClients.add(it) }
    }

    private fun serviceConfigStore() =
        createJsonConfigStore(
            """
            {
               "services": {
                      "account": { "host": "localhost", "port": $ACCOUNT_SERVICE_PORT },
                      "persona": { "host": "localhost", "port": $PERSONA_SERVICE_PORT },
                      "flow": { "host": "localhost", "port": $FLOW_SERVICE_PORT },
                      "model": { "host": "localhost", "port": $MODEL_SERVICE_PORT },
                      "scenario": { "host": "localhost", "port": $SCENARIO_SERVICE_PORT },
                      "browseragent": { "host": "localhost", "port": $BROWSER_AGENT_SERVICE_PORT },
                      "interview": { "host": "localhost", "port": $INTERVIEW_SERVICE_PORT }
               },
               "gateways": {
                      "metis": { "host": "localhost", "port": $METIS_GATEWAY_PORT }
               }
             }
        """
        )

    private fun serviceConfigStore(
        type: String,
        component: String,
        port: Int,
        host: String = "localhost",
    ) =
        createJsonConfigStore(
            """
            {
               "$type": {
                    "$component": { "host": "$host", "port": $port }
               }
             }
        """
        )

    private fun setupClientVertx(options: ConfigStoreOptions): Pair<Vertx, JsonObject> {
        val vertx =
            Vertx.vertx(
                VertxOptions().apply {
                    maxEventLoopExecuteTime = Long.MAX_VALUE
                    maxWorkerExecuteTime = Long.MAX_VALUE
                }
            )

        val retrieverOption = ConfigRetrieverOptions().apply { addStore(options) }
        val configRetriever = ConfigRetriever.create(vertx, retrieverOption)
        val config = configRetriever.config.toCompletionStage().toCompletableFuture().get()
        return Pair(vertx, config)
    }

    override fun close(): Unit = runBlocking {
        logger.info("Shutting down apps...")
        startedApps.forEach { it.close() }
        logger.info("Shutting down clients...")
        createdClients.forEach { it.close() }
        logger.info("Shutting down database...")
        dbServer?.stop()
    }
}
