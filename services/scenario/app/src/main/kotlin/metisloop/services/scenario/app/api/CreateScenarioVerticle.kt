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
import metisloop.workflow.flows.prompt.template.Step
import metisloop.workflow.flows.shared.FlowName
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerInputKt.exploratoryInput
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerInputKt.inputPersona as scenarioRunnerInputPersona
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerInputKt.regressionInput
import metisloop.workflows.flows.scenariorunner.v1.scenarioRunnerInput
import metisloop.workflows.flows.scenariosteps.v1.ScenarioStepsEvent
import metisloop.workflows.flows.scenariosteps.v1.ScenarioStepsInputKt.inputObjective
import metisloop.workflows.flows.scenariosteps.v1.ScenarioStepsInputKt.inputPersona as scenarioStepsInputPersona
import metisloop.workflows.flows.scenariosteps.v1.scenarioStepsInput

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
    fun onCreateScenarioRequest(message: Message<CreateScenarioRequest>) {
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
        val scenarioPersona = scenarioRunnerInputPersona {
            description = "Tech Savy QA"
            traits.add("tech-savy")
        }

        val runnerInput =
            when (request.scenarioType) {
                ScenarioType.SCENARIO_TYPE_EXPLORATORY ->
                    scenarioRunnerInput {
                        this.exploratoryInput = exploratoryInput { persona = scenarioPersona }
                    }
                ScenarioType.SCENARIO_TYPE_REGRESSION ->
                    scenarioRunnerInput {
                        this.regressionInput = regressionInput { persona = scenarioPersona }
                    }
                else -> TODO()
            }

        // val runnerPersona = runnerPersona {}

        // flowService.createFlow(FlowName.SCENARIO_RUNNER_V1, scenario)

        try {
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
                    logInfo(
                        "Creating objective $index with ID: $objectiveId for scenario: $scenarioId"
                    )
                    objectiveDao.insert(
                        scenarioId = scenarioId,
                        objectiveId = objectiveId,
                        goal = objective.goal,
                        expectation =
                            if (objective.hasExpectation()) objective.expectation else null,
                    )
                }
            }

            message.reply(
                createScenarioResponse {
                    this.status = successStatus()
                    this.id = scenarioId
                }
            )
        } catch (e: Exception) {
            logError("Error creating scenario", e)
            message.reply(
                createScenarioResponse {
                    this.status = failStatus(StatusErrors.INTERNAL_ERROR_STATUS_ERROR)
                }
            )
        }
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
        val input = scenarioStepsInput {
            persona = scenarioStepsInputPersona {
                description = "QA Engineer"
                traits.add("tech-savvy")
            }
            objective = inputObjective {
                description = "Test user login functionality"
                expectation = "Login in page appears"
            }
        }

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
