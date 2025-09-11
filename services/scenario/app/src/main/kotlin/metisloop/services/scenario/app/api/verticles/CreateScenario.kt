package metisloop.services.scenario.app.api.verticles

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.services.flow.api.observer.FlowEventsObserver
import metisloop.services.persona.api.Persona
import metisloop.services.scenario.api.CreateScenarioRequest
import metisloop.services.scenario.api.ScenarioType
import metisloop.services.scenario.api.createScenarioResponse
import metisloop.services.scenario.app.ScenarioConst
import metisloop.services.scenario.app.ScenarioContext
import metisloop.services.scenario.app.api.ScenarioMapper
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
class CreateScenario(context: ScenarioContext) : BaseVerticle() {

    private val regressionStepsDao = context.daoFactory.createRegressionStepsDao()
    private val scenarioDao = context.daoFactory.createScenarioDao()
    private val objectiveDao = context.daoFactory.createObjectiveDao()
    private val transactionManager = context.daoFactory.createTransactionManager()

    private val flowService = context.flowServiceClient.service()
    private val personaService = context.personaServiceClient.service()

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

        val persona =
            personaService.fetchPersona(request.personaId)
                ?: return message.reply(
                    createScenarioResponse {
                        this.status = failStatus(StatusErrors.NOT_FOUND_STATUS_ERROR)
                    }
                )

        val objectivesWithId =
            request.objectivesList.map {
                val objectiveId = createUUID()
                ObjectiveWithId(objectiveId, it)
            }

        val regressionStepsWithIds: List<StepWithIds> =
            if (request.scenarioType == ScenarioType.SCENARIO_TYPE_REGRESSION) {
                objectivesWithId
                    .map { it.objectiveId to generateRegressionSteps(persona, it.objective) }
                    .flatMap {
                        val objectiveId = it.first
                        it.second.map { step ->
                            val stepId = createUUID()
                            StepWithIds(stepId, objectiveId, step)
                        }
                    }
            } else {
                emptyList()
            }

        val runnerInput =
            when (request.scenarioType) {
                ScenarioType.SCENARIO_TYPE_EXPLORATORY -> {
                    val builder =
                        ExploratoryInputBuilder()
                            .setPeronsa(persona.name, persona.traitsList.map { it.name })
                    objectivesWithId.forEach { objectivesWithId ->
                        builder.addObjective(
                            objectivesWithId.objectiveId,
                            objectivesWithId.objective.goal,
                            objectivesWithId.objective.expectation,
                        )
                    }
                    builder.build()
                }

                ScenarioType.SCENARIO_TYPE_REGRESSION -> {
                    val objectiveIdToSteps = regressionStepsWithIds.groupBy { it.objectiveId }
                    val builder =
                        RegressionInputBuilder()
                            .setPeronsa(persona.name, persona.traitsList.map { it.name })
                    objectivesWithId.forEach { objectivesWithId ->
                        val objectiveId = objectivesWithId.objectiveId
                        builder.addObjective(
                            objectiveId,
                            objectivesWithId.objective.goal,
                            objectivesWithId.objective.expectation,
                        )
                        objectiveIdToSteps[objectiveId]?.forEach { stepWithIds ->
                            builder.addStep(
                                stepWithIds.objectiveId,
                                stepWithIds.stepId,
                                stepWithIds.step.name,
                                stepWithIds.step.description,
                            )
                        }
                    }

                    builder.build()
                }
                else ->
                    throw IllegalStateException(
                        "Unexpected Scenario Type : ${request.scenarioType}"
                    )
            }

        val flowId = flowService.createFlow(FlowName.SCENARIO_RUNNER_V1, runnerInput)

        logInfo("Flow created with Flow ID:  $flowId")

        val scenarioId = createUUID()
        logInfo("Creating scenario with ID: $scenarioId")
        transactionManager.withDaos(scenarioDao, objectiveDao, regressionStepsDao) {
            scenarioDao.insert(
                scenarioId = scenarioId,
                flowId = flowId,
                personaId = request.personaId,
                scenarioType = ScenarioMapper.fromProtoScenarioType(request.scenarioType),
                name = request.name,
                description = request.description,
                initialUrl = request.initialUrl,
            )

            // Insert objectives in same transaction
            objectivesWithId.forEachIndexed { index, objectiveWithId ->
                logInfo(
                    "Creating objective $index with ID: ${objectiveWithId.objectiveId} for scenario: $scenarioId"
                )
                val objective = objectiveWithId.objective
                objectiveDao.insert(
                    scenarioId = scenarioId,
                    objectiveId = objectiveWithId.objectiveId,
                    goal = objective.goal,
                    expectation = if (objective.hasExpectation()) objective.expectation else null,
                )
            }

            regressionStepsWithIds.forEach { stepWithIds ->
                val objectiveId = stepWithIds.objectiveId
                val stepId = stepWithIds.stepId
                val step = stepWithIds.step
                logInfo("Persisting step $${step.name} for objective $objectiveId with id $stepId")
                regressionStepsDao.insert(objectiveId, stepId, step.name, step.description)
            }
        }

        notifySlack("Created new scenario '${request.name}'", ":jigsaw:")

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

    private suspend fun generateRegressionSteps(
        persona: Persona,
        objective: CreateScenarioRequest.Objective,
    ): List<ScenarioStepsEvent.Step> {
        val input =
            ScenarioStepsInputBuilder()
                .setPeronsa(persona.name, persona.traitsList.map { it.toString() })
                .setObjective(objective.goal, objective.expectation)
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

    data class ObjectiveWithId(
        val objectiveId: String,
        val objective: CreateScenarioRequest.Objective,
    )

    data class StepWithIds(
        val stepId: String,
        val objectiveId: String,
        val step: ScenarioStepsEvent.Step,
    )
}
