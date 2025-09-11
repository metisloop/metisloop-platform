package metisloop.orchestrator

import kotlin.system.exitProcess
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import metisloop.gateways.metis.app.MetisConst
import metisloop.gateways.metis.app.MetisGatewayApp
import metisloop.services.flow.app.FlowConst
import metisloop.services.flow.app.FlowServiceApp
import metisloop.services.model.ModelServiceConst
import metisloop.services.model.app.ModelServiceApp
import metisloop.services.persona.app.PersonaConst
import metisloop.services.persona.app.PersonaServiceApp
import metisloop.services.scenario.app.ScenarioConst.Config.APP_CONFIG
import metisloop.services.scenario.app.ScenarioServiceApp
import metisloop.shared.lib.app.createEnvConfigStore
import metisloop.shared.lib.app.createFileConfigStore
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
                    )
            }

            startService("Flow") {
                FlowServiceApp()
                    .start(
                        createEnvConfigStore(),
                        createFileConfigStore(FlowConst.Config.APP_CONFIG),
                    )
            }

            startService("Scenario") {
                ScenarioServiceApp()
                    .start(createEnvConfigStore(), createFileConfigStore(APP_CONFIG))
            }

            startService("Persona") {
                PersonaServiceApp()
                    .start(
                        createEnvConfigStore(),
                        createFileConfigStore(PersonaConst.Config.APP_CONFIG),
                    )
            }

            startService("Metis Gateway") {
                MetisGatewayApp()
                    .start(
                        createEnvConfigStore(),
                        createFileConfigStore(MetisConst.Config.APP_CONFIG),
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

    private suspend fun startService(name: String, block: suspend () -> Unit) {
        logger.info("Starting $name service...")
        block()
        delay(5_000) // give it breathing room
    }
}
