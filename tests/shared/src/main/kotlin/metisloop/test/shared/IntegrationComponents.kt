package metisloop.test.shared

import io.vertx.config.ConfigRetriever
import io.vertx.config.ConfigRetrieverOptions
import io.vertx.config.ConfigStoreOptions
import io.vertx.core.Vertx
import io.vertx.core.VertxOptions
import io.vertx.core.json.JsonObject
import metisloop.services.persona.api.PersonaServiceClient
import metisloop.services.persona.app.PersonaConst
import metisloop.services.persona.app.PersonaServiceApp
import metisloop.shared.api.client.AppClient
import metisloop.shared.lib.app.App
import metisloop.shared.lib.app.createDotEnvConfigStore
import metisloop.shared.lib.app.createFileConfigStore
import metisloop.shared.lib.app.createJsonConfigStore

const val PERSONA_SERVICE_PORT = 8080

class IntegrationComponents {

    private val startedApps = mutableListOf<App>()
    private val createClients = mutableListOf<AppClient>()

    fun startPersonaService(port: Int = PERSONA_SERVICE_PORT) =
        PersonaServiceApp()
            .also { startedApps.add(it) }
            .start(
                createDotEnvConfigStore(),
                createFileConfigStore(PersonaConst.Config.APP_CONFIG),
                createJsonConfigStore("""{ "grpc_server": {"port": $port }}"""),
                serviceConfigStore(),
            )

    fun createPersonaServiceClient(port: Int = PERSONA_SERVICE_PORT): PersonaServiceClient {
        val (vertx, config) = setupClientVertx(serviceConfigStore("services", "persona", port))
        return PersonaServiceClient(vertx, config).also { createClients.add(it) }
    }

    fun shutdownAll() {
        createClients.forEach { it.stop() }
        startedApps.forEach { it.stop() }
    }

    private fun serviceConfigStore() =
        createJsonConfigStore(
            """
            {
               "services": {
                      "persona": { "host": "localhost", "port": $PERSONA_SERVICE_PORT }
               }
             }
        """
        )

    private fun serviceConfigStore(type: String, component: String, port: Int) =
        createJsonConfigStore(
            """
            {
               "$type": {
                    "$component": { "host": "localhost", "port": $port }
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
}
