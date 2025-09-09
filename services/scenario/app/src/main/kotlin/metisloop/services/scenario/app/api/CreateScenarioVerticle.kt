package metisloop.services.scenario.app.api

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.services.flow.api.client.FlowServiceClient
import metisloop.services.flow.api.observer.FlowEventsObserver
import metisloop.services.scenario.ScenarioConst
import metisloop.services.scenario.api.CreateScenarioRequest
import metisloop.services.scenario.api.ScenarioType
import metisloop.services.scenario.api.createScenarioResponse
import metisloop.services.scenario.app.api.ScenarioMapper.fromProtoScenarioType
import metisloop.services.scenario.db.ScenarioDaoFactory
import metisloop.shared.lib.createUUID
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler
import metisloop.shared.proto.ext.failStatus
import metisloop.shared.proto.ext.successStatus
import metisloop.shared.proto.status.StatusErrors
import metisloop.workflow.flows.shared.FlowName
import metisloop.workflows.flows.scenariorunner.ExploratoryInputBuilder
import metisloop.workflows.flows.scenariorunner.RegressionInputBuilder
import metisloop.workflows.flows.scenariosteps.ScenarioStepsInputBuilder
import metisloop.workflows.flows.scenariosteps.v1.ScenarioStepsEvent

@Suppress("unused")
class CreateScenarioVerticle(daoFactory: ScenarioDaoFactory, flowServiceClient: FlowServiceClient) :
    BaseVerticle() {

    private val scenarioDao = daoFactory.createScenarioDao()
    private val objectiveDao = daoFactory.createObjectiveDao()
    private val transactionManager = daoFactory.createTransactionManager()

    private val flowService = flowServiceClient.service()

    override fun resolveAddress(config: JsonObject): String {
        return ScenarioConst.VerticleAddress.CREATE_SCENARIO_ADDRESS
    }

    @MessageHandler
    suspend fun onCreateScenarioRequest(message: Message<CreateScenarioRequest>) {
        val request = message.body()
        logInfo("Received request to create scenario: $request")

        val validationError = validateCreateScenarioRequest(request)
        if (validationError != null) {
            logError("Validation failed: $validationError")
            return message.reply(
                createScenarioResponse {
                    this.status = failStatus(StatusErrors.VALIDATION_STATUS_ERROR)
                }
            )
        }

        val scenarioId = createUUID()
        logInfo("Creating scenario with ID: $scenarioId")
        transactionManager.withDaos(scenarioDao, objectiveDao) {
            scenarioDao.insert(
                name = request.name,
                description = request.description,
                personaId = request.personaId,
                scenarioType = fromProtoScenarioType(request.scenarioType),
                initialUrl = request.initialUrl,
                scenarioId = scenarioId,
            )

            // Insert objectives in same transaction
            request.objectivesList.forEachIndexed { index, objective ->
                val objectiveId = createUUID()
                logInfo("Creating objective $index with ID: $objectiveId for scenario: $scenarioId")
                objectiveDao.insert(
                    scenarioId = scenarioId,
                    objectiveId = objectiveId,
                    goal = objective.goal,
                    expectation = if (objective.hasExpectation()) objective.expectation else null,
                )
            }
        }

        val runnerInput =
            when (request.scenarioType) {
                ScenarioType.SCENARIO_TYPE_EXPLORATORY -> {
                    ExploratoryInputBuilder()
                        .setPeronsa("tech savvy QA tester", listOf("curious"))
                        .addObjective(
                            "id",
                            "login to landing page of website",
                            "landing page of website is available",
                        )
                        .build()
                }

                ScenarioType.SCENARIO_TYPE_REGRESSION -> {
                    // for each objective, generate steps, allocate unique id, persist them and link
                    // to objective
                    // val steps = generateScenarioSteps()
                    RegressionInputBuilder()
                        .setPeronsa("tech savvy QA tester", listOf("curious"))
                        .addObjective(
                            "id1",
                            "login to landing page of website",
                            "landing page of website is available",
                        )
                        .addStep("id1", "s1", "navigate to site", "navigate to https://demo")
                        .build()
                }

                else ->
                    throw IllegalStateException(
                        "Unexpected Scenario Type : ${request.scenarioType}"
                    )
            }

        val flowId = flowService.createFlow(FlowName.SCENARIO_RUNNER_V1, runnerInput)

        logInfo("Update database table with $flowId")

        message.reply(
            createScenarioResponse {
                this.status = successStatus()
                this.id = scenarioId
            }
        )
    }

    private fun validateCreateScenarioRequest(request: CreateScenarioRequest): String? {
        if (request.name.isBlank()) {
            return "Name cannot be empty"
        }
        if (request.description.isBlank()) {
            return "Description cannot be empty"
        }
        if (request.personaId.isBlank()) {
            return "Persona ID cannot be empty"
        }
        if (request.scenarioType == ScenarioType.SCENARIO_TYPE_UNSPECIFIED) {
            return "Scenario type must be specified (SCENARIO_TYPE_UNSPECIFIED is not allowed)"
        }
        if (request.initialUrl.isBlank()) {
            return "Initial URL cannot be empty"
        }
        if (request.objectivesList.isEmpty()) {
            return "At least one objective must be specified"
        }
        for (objective in request.objectivesList) {
            if (objective.goal.isBlank()) {
                return "Objective goal cannot be empty"
            }
        }
        return null
    }

    private suspend fun generateScenarioSteps(): List<ScenarioStepsEvent.Step> {
        val input =
            ScenarioStepsInputBuilder()
                .setPeronsa("QA Engineer", listOf("tech-savy"))
                .setObjective("Test user login functionality", "Login in page appears")
                .build()

        FlowEventsObserver(ScenarioStepsEvent.parser()).use { observer ->
            flowService.createAndRunFlow(FlowName.SCENARIO_STEPS_V1, input, observer.observe())
            val event: ScenarioStepsEvent? = observer.awaitEvent { it.hasStepsGenerated() }
            if (event != null) {
                return event.stepsGenerated.stepsList
            }
        }
        return emptyList()
    }
}
