package metisloop.services.scenario.app.api.verticles

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.services.scenario.api.CreateScenarioRequest
import metisloop.services.scenario.api.createScenarioResponse
import metisloop.services.scenario.api.ext.isUnspecified
import metisloop.services.scenario.app.ScenarioConst
import metisloop.services.scenario.app.ScenarioContext
import metisloop.services.scenario.app.api.ScenarioMapper
import metisloop.shared.lib.createUUID
import metisloop.shared.lib.ext.successStatus
import metisloop.shared.lib.lang.ValidationException
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler
import metisloop.workflow.flows.shared.FlowName
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerInput

@Suppress("unused")
class CreateScenario(context: ScenarioContext) : BaseVerticle() {

    private val scenarioDao = context.daoFactory.createScenarioDao()
    private val objectiveDao = context.daoFactory.createObjectivesDao()
    private val transactionManager = context.daoFactory.createTransactionManager()

    private val flowService = context.flowServiceClient.service()


    override fun resolveAddresses(config: JsonObject) = buildList {
        add(ScenarioConst.VerticleAddress.CREATE_SCENARIO_ADDRESS)
    }

    @MessageHandler
    suspend fun onCreateScenarioRequest(message: Message<CreateScenarioRequest>) {
        val request = message.body()
        logInfo("Received request to create scenario: $request")

        validateRequest(request)


        val objectives = assignIdsToObjectives(request.objectivesList)



        val scenarioId = persistScenario(request, objectives)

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
                request.scenarioType.isUnspecified() ->
                    "Scenario type must be specified is not allowed"

                request.initialUrl.isBlank() -> "Initial URL cannot be empty"
                request.objectivesList.isEmpty() -> "At least one objective must be specified"
                request.objectivesList.any { it.goal.isBlank() } -> "Objective goal cannot be empty"
                else -> null
            }
        if (error != null) throw ValidationException(error)
    }



    private fun assignIdsToObjectives(
        objectives: List<CreateScenarioRequest.Objective>
    ): List<ObjectiveWithId> {
        return objectives.map { ObjectiveWithId(createUUID(), it) }
    }

    fun createScenarioFlow(runnerInput: ScenarioRunnerInput): String {
        val flowId = flowService.createFlow(FlowName.SCENARIO_RUNNER_V1, runnerInput)
        logInfo("Flow created with Flow ID: $flowId")
        return flowId
    }

    private fun persistScenario(
        request: CreateScenarioRequest,
        objectives: List<ObjectiveWithId>,
    ): String {
        val scenarioId = createUUID()
        logInfo("Creating scenario with ID: $scenarioId")

        transactionManager.withDaos(scenarioDao, objectiveDao) {
            scenarioDao.insert(
                orgId = request.orgId,
                scenarioId = scenarioId,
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
        }

        return scenarioId
    }

    data class ObjectiveWithId(
        val objectiveId: String,
        val objective: CreateScenarioRequest.Objective,
    )
}
