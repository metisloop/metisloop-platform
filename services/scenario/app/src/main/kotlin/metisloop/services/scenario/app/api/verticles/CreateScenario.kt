package metisloop.services.scenario.app.api.verticles

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.services.flow.api.observer.FlowEventsObserver
import metisloop.services.persona.api.Persona
import metisloop.services.persona.api.getPersonaRequest
import metisloop.services.scenario.api.CreateScenarioRequest
import metisloop.services.scenario.api.ScenarioType
import metisloop.services.scenario.api.createScenarioResponse
import metisloop.services.scenario.api.ext.isExploratory
import metisloop.services.scenario.api.ext.isRegression
import metisloop.services.scenario.api.ext.isUnspecified
import metisloop.services.scenario.app.ScenarioConst
import metisloop.services.scenario.app.ScenarioContext
import metisloop.services.scenario.app.api.ScenarioMapper
import metisloop.shared.lib.createUUID
import metisloop.shared.lib.ext.isNotFound
import metisloop.shared.lib.ext.requireSuccess
import metisloop.shared.lib.ext.successStatus
import metisloop.shared.lib.lang.NotFoundException
import metisloop.shared.lib.lang.ValidationException
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler
import metisloop.workflow.flows.shared.FlowName
import metisloop.workflows.flows.regressionsteps.model.RegressionStepsInputBuilder
import metisloop.workflows.flows.regressionsteps.v1.RegressionStepsEvent
import metisloop.workflows.flows.scenariorunner.builder.ExploratoryInputBuilder
import metisloop.workflows.flows.scenariorunner.builder.RegressionInputBuilder
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerInput

@Suppress("unused")
class CreateScenario(context: ScenarioContext) : BaseVerticle() {

    private val regressionStepsDao = context.daoFactory.createRegressionStepsDao()
    private val scenarioDao = context.daoFactory.createScenarioDao()
    private val objectiveDao = context.daoFactory.createObjectiveDao()
    private val transactionManager = context.daoFactory.createTransactionManager()

    private val flowService = context.flowServiceClient.service()
    private val personaServiceClient = context.personaServiceClient

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(ScenarioConst.VerticleAddress.CREATE_SCENARIO_ADDRESS)
    }

    @MessageHandler
    suspend fun onCreateScenarioRequest(message: Message<CreateScenarioRequest>) {
        val request = message.body()
        logInfo("Received request to create scenario: $request")

        validateRequest(request)

        val persona = fetchPersona(message.headers(), request.personaId)

        val objectives = assignIdsToObjectives(request.objectivesList)

        val scenarioType = request.scenarioType
        val regressionSteps = generateStepsIfNeeded(scenarioType, persona, objectives)
        val runnerInput =
            buildRunnerInput(scenarioType, persona, objectives, regressionSteps, request.initialUrl)
        val flowId = createScenarioFlow(runnerInput)

        val scenarioId = persistScenario(request, flowId, objectives, regressionSteps)

        notifySlack("Created new scenario '${request.name}'", ":jigsaw:")

        message.reply(
            createScenarioResponse {
                this.status = successStatus()
                this.id = scenarioId
            }
        )
    }

    private fun validateRequest(request: CreateScenarioRequest) {
        val error =
            when {
                request.orgId.isBlank() -> "Name cannot be empty"
                request.name.isBlank() -> "Name cannot be empty"
                request.description.isBlank() -> "Description cannot be empty"
                request.personaId.isBlank() -> "Persona ID cannot be empty"
                request.scenarioType.isUnspecified() ->
                    "Scenario type must be specified is not allowed"
                request.initialUrl.isBlank() -> "Initial URL cannot be empty"
                request.objectivesList.isEmpty() -> "At least one objective must be specified"
                request.objectivesList.any { it.goal.isBlank() } -> "Objective goal cannot be empty"
                else -> null
            }
        if (error != null) throw ValidationException(error)
    }

    private fun fetchPersona(busHeaders: io.vertx.core.MultiMap, personaId: String): Persona {
        val response =
            personaServiceClient.getPersona(busHeaders, getPersonaRequest { this.id = personaId })
        if (response.status.isNotFound()) {
            throw NotFoundException()
        }
        response.status.requireSuccess("Get Persona failed for $personaId")
        return response.persona
    }

    private fun assignIdsToObjectives(
        objectives: List<CreateScenarioRequest.Objective>
    ): List<ObjectiveWithId> {
        return objectives.map { ObjectiveWithId(createUUID(), it) }
    }

    private fun buildRunnerInput(
        scenarioType: ScenarioType,
        persona: Persona,
        objectives: List<ObjectiveWithId>,
        regressionSteps: List<StepWithIds>,
        initialUrl: String,
    ): ScenarioRunnerInput { // Could be a sealed type if builders share a parent
        return when {
            scenarioType.isExploratory() -> {
                ExploratoryInputBuilder()
                    .apply {
                        setPeronsa(persona.name, persona.traitsList.map { it.name })
                        setInitialUrl(initialUrl)
                        objectives.forEach {
                            addObjective(it.objectiveId, it.objective.goal, it.objective.assertion)
                        }
                    }
                    .build()
            }
            scenarioType.isRegression() ->
                RegressionInputBuilder()
                    .apply {
                        setPeronsa(persona.name, persona.traitsList.map { it.name })
                        setInitialUrl(initialUrl)
                        val stepsByObjective = regressionSteps.groupBy { it.objectiveId }
                        objectives.forEach { obj ->
                            addObjective(
                                obj.objectiveId,
                                obj.objective.goal,
                                obj.objective.assertion,
                            )
                            stepsByObjective[obj.objectiveId]?.forEach { step ->
                                addStep(
                                    step.objectiveId,
                                    step.stepId,
                                    step.step.name,
                                    step.step.description,
                                )
                            }
                        }
                    }
                    .build()

            else -> throw IllegalStateException("Unexpected Scenario Type: $scenarioType")
        }
    }

    fun createScenarioFlow(runnerInput: ScenarioRunnerInput): String {
        val flowId = flowService.createFlow(FlowName.SCENARIO_RUNNER_V1, runnerInput)
        logInfo("Flow created with Flow ID: $flowId")
        return flowId
    }

    private fun persistScenario(
        request: CreateScenarioRequest,
        flowId: String,
        objectives: List<ObjectiveWithId>,
        regressionSteps: List<StepWithIds>,
    ): String {
        val scenarioId = createUUID()
        logInfo("Creating scenario with ID: $scenarioId")

        transactionManager.withDaos(scenarioDao, objectiveDao, regressionStepsDao) {
            scenarioDao.insert(
                orgId = request.orgId,
                scenarioId = scenarioId,
                flowId = flowId,
                personaId = request.personaId,
                scenarioType = ScenarioMapper.fromProtoScenarioType(request.scenarioType),
                name = request.name,
                description = request.description,
                initialUrl = request.initialUrl,
            )

            objectives.forEachIndexed { index, objective ->
                logInfo(
                    "Creating objective $index with ID: ${objective.objectiveId} for scenario: $scenarioId"
                )
                objectiveDao.insert(
                    scenarioId = scenarioId,
                    objectiveId = objective.objectiveId,
                    goal = objective.objective.goal,
                    assertion = objective.objective.takeIf { it.hasAssertion() }?.assertion,
                )
            }

            regressionSteps.forEach { step ->
                logInfo(
                    "Persisting step ${step.step.name} for objective ${step.objectiveId} with id ${step.stepId}"
                )
                regressionStepsDao.insert(
                    step.objectiveId,
                    step.stepId,
                    step.step.name,
                    step.step.description,
                )
            }
        }

        return scenarioId
    }

    private suspend fun generateStepsIfNeeded(
        scenarioType: ScenarioType,
        persona: Persona,
        objectives: List<ObjectiveWithId>,
    ): List<StepWithIds> {
        if (!scenarioType.isRegression()) {
            return emptyList()
        }
        return objectives
            .map { it.objectiveId to generateRegressionSteps(persona, it.objective) }
            .flatMap { (objectiveId, steps) ->
                steps.map { step -> StepWithIds(createUUID(), objectiveId, step) }
            }
    }

    private suspend fun generateRegressionSteps(
        persona: Persona,
        objective: CreateScenarioRequest.Objective,
    ): List<RegressionStepsEvent.Step> {
        val input =
            RegressionStepsInputBuilder()
                .setPeronsa(persona.name, persona.traitsList.map { it.toString() })
                .setObjective(objective.goal, objective.assertion)
                .build()

        FlowEventsObserver(RegressionStepsEvent.parser()).use { observer ->
            flowService.createAndRunFlow(FlowName.REGRESSION_STEPS_V1, input, observer.observe())
            val event = observer.awaitEvent { it.hasStepsGenerated() }
            if (event != null) return event.stepsGenerated.stepsList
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
        val step: RegressionStepsEvent.Step,
    )
}
