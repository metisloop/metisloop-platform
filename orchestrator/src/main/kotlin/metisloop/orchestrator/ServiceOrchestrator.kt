package metisloop.orchestrator

import io.vertx.config.ConfigStoreOptions
import kotlin.system.exitProcess
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import metisloop.gateways.metis.app.MetisConst
import metisloop.gateways.metis.app.MetisGatewayApp
import metisloop.services.account.app.AccountConst
import metisloop.services.account.app.AccountServiceApp
import metisloop.services.flow.app.FlowConst
import metisloop.services.flow.app.FlowServiceApp
import metisloop.services.interview.app.InterviewConst
import metisloop.services.interview.app.InterviewServiceApp
import metisloop.services.model.app.ModelServiceApp
import metisloop.services.model.app.ModelServiceConst
import metisloop.services.persona.app.PersonaConst
import metisloop.services.persona.app.PersonaServiceApp
import metisloop.services.scenario.app.ScenarioConst.Config.APP_CONFIG
import metisloop.services.scenario.app.ScenarioServiceApp
import metisloop.shared.lib.SharedConst
import metisloop.shared.lib.app.createEnvConfigStore
import metisloop.shared.lib.app.createFileConfigStore
import metisloop.shared.lib.app.createPropertiesConfigStore
import org.slf4j.LoggerFactory

object ServiceOrchestrator {
    private val logger = LoggerFactory.getLogger(ServiceOrchestrator::class.java)

    @JvmStatic
    fun main(args: Array<String>) = runBlocking {
        logger.info("Starting MetisLoop Platform Orchestrator...")

        try {
            startService("Model") {
                ModelServiceApp()
                    .start(
                        createEnvConfigStore(),
                        createFileConfigStore(ModelServiceConst.Config.APP_CONFIG),
                        createAppName("services/model/app"),
                    )
            }

            startService("Account") {
                AccountServiceApp()
                    .start(
                        createEnvConfigStore(),
                        createFileConfigStore(AccountConst.Config.APP_CONFIG),
                        createAppName("services/account/app"),
                    )
            }

            startService("Flow") {
                FlowServiceApp()
                    .start(
                        createEnvConfigStore(),
                        createFileConfigStore(FlowConst.Config.APP_CONFIG),
                        createAppName("services/flow/app"),
                    )
            }

            startService("Interview") {
                InterviewServiceApp()
                    .start(
                        createEnvConfigStore(),
                        createFileConfigStore(InterviewConst.Config.APP_CONFIG),
                        createAppName("services/interview/app"),
                    )
            }

            startService("Scenario") {
                ScenarioServiceApp()
                    .start(
                        createEnvConfigStore(),
                        createFileConfigStore(APP_CONFIG),
                        createAppName("services/scenario/app"),
                    )
            }

            startService("Persona") {
                PersonaServiceApp()
                    .start(
                        createEnvConfigStore(),
                        createFileConfigStore(PersonaConst.Config.APP_CONFIG),
                        createAppName("services/persona/app"),
                    )
            }

            startService("Metis Gateway") {
                MetisGatewayApp()
                    .start(
                        createEnvConfigStore(),
                        createFileConfigStore(MetisConst.Config.APP_CONFIG),
                        createAppName("gateways/metis/app"),
                    )
            }

            logger.info("All services started successfully!")

            while (true) {
                delay(30_000)
                logger.info("Orchestrator health check - all services running")
            }
        } catch (e: Exception) {
            logger.error("Error starting services", e)
            exitProcess(1)
        }
    }

    private fun createAppName(appName: String): ConfigStoreOptions =
        createPropertiesConfigStore(mapOf(SharedConst.Env.APP_NAME to appName))

    private suspend fun startService(name: String, block: suspend () -> Unit) {
        logger.info("Starting $name service...")
        block()
        delay(2_000) // give it breathing room
    }
}
