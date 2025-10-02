package metisloop.services.flow.app.api

import io.vertx.core.Vertx
import metisloop.shared.lib.verticle.VerticleDeployer
import metisloop.workflow.controller.ControllerContext
import metisloop.workflow.controller.createControllerAddress
import metisloop.workflow.controller.ext.buildController
import metisloop.workflow.flows.shared.FlowRegistry
import metisloop.workflow.graph.WorkflowPrinter
import org.slf4j.LoggerFactory

class ControllerDeployer(private val vertx: Vertx, private val flowRegistry: FlowRegistry) {

    private val logger = LoggerFactory.getLogger(this::class.java)

    suspend fun deploy(params: ControllerDeploymentParams): ControllerDeploymentResult {

        // Step 1: Resolve workflow definition from registry
        val resolved =
            flowRegistry.resolve(params.flowName)
                ?: throw ControllerDeploymentException(
                    "Workflow definition not found: ${params.flowName}"
                )

        val (flowBuilder, flowDomain) = resolved
        val workflow = flowBuilder.build()

        logger.info("Graph structure for ${params.flowName} (flow: ${params.flowId})")
        logger.info(WorkflowPrinter.printWorkflow(workflow))

        // Step 2: Create ControllerContext
        val controller =
            workflow.buildController(
                ControllerContext.create(
                    workflowId = params.flowId,
                    runId = params.runId,
                    workflowName = params.flowName,
                    eventAddress = params.eventAddress,
                    domain = flowDomain,
                    hibernateEnabled = params.hibernateEnabled,
                    enableStateRecovery = params.enableStateRecovery,
                )
            )

        // Step 3: Deploy the controller
        val controllerAddress = createControllerAddress(params.runId)
        val deploymentId =
            VerticleDeployer(vertx)
                .apply { addWorker { controller } }
                .deployAll()
                .deployedIds()
                .first()

        logger.info(
            "Controller deployed at address: $controllerAddress with deployment ID: $deploymentId"
        )

        return ControllerDeploymentResult(
            deploymentId = deploymentId,
            controllerAddress = controllerAddress,
        )
    }
}

data class ControllerDeploymentParams(
    val flowId: String,
    val flowName: String,
    val runId: String,
    val eventAddress: String,
    val hibernateEnabled: Boolean = false,
    val enableStateRecovery: Boolean = false,
)

data class ControllerDeploymentResult(val deploymentId: String, val controllerAddress: String)

class ControllerDeploymentException(message: String, cause: Throwable? = null) :
    Exception(message, cause)
