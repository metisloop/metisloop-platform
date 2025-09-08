package metisloop.services.scenario.app.api

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.services.flow.api.client.FlowServiceClient
import metisloop.services.model.api.client.ModelServiceClient
import metisloop.services.scenario.ScenarioConst
import metisloop.services.scenario.api.CreateScenarioRequest
import metisloop.services.scenario.api.RunScenarioRequest
import metisloop.services.scenario.api.createScenarioResponse
import metisloop.services.scenario.api.runScenarioResponse
import metisloop.services.scenario.db.ScenarioDaoFactory
import metisloop.shared.lib.db.createEntityId
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler
import metisloop.shared.proto.ext.failStatus
import metisloop.shared.proto.ext.successStatus
import metisloop.shared.proto.status.StatusErrors

@Suppress("unused")
class ScenarioWriteVerticle(
    daoFactory: ScenarioDaoFactory,
    flowServiceClient: FlowServiceClient,
    modelServiceClient: ModelServiceClient,
) : BaseVerticle() {

    private val scenarioDao = daoFactory.createScenarioDao()
    private val objectiveDao = daoFactory.createObjectiveDao()
    private val transactionManager = daoFactory.createTransactionManager()

    private val flowService = flowServiceClient.service()
    private val modelService = modelServiceClient.chatService()

    override fun resolveAddress(config: JsonObject): String {
        return ScenarioConst.VerticleAddress.WRITE_SCENARIO_ADDRESS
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

        try {
            val scenarioId = createEntityId()
            logInfo("Creating scenario with ID: $scenarioId")
            transactionManager.withDaos(scenarioDao, objectiveDao) {
                scenarioDao.insert(
                    name = request.name,
                    description = request.description,
                    personaId = request.personaId,
                    scenarioType = ScenarioMapper.fromProtoScenarioType(request.scenarioType),
                    initialUrl = request.initialUrl,
                    scenarioId = scenarioId,
                )

                // Insert objectives in same transaction
                request.objectivesList.forEachIndexed { index, objective ->
                    val objectiveId = createEntityId()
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

    @MessageHandler
    fun onRunScenarioRequest(message: Message<RunScenarioRequest>) {
        val request = message.body()
        logInfo("Received request to run scenario: $request")

        val validationError = validateRunScenarioRequest(request)
        if (validationError != null) {
            logError("Validation failed: $validationError")
            return message.reply(
                runScenarioResponse {
                    this.status = failStatus(StatusErrors.VALIDATION_STATUS_ERROR)
                }
            )
        }

        try {
            // 1. Verify the scenario exists
            val scenario = scenarioDao.findByScenarioId(request.scenarioId)
            if (scenario == null) {
                return message.reply(
                    runScenarioResponse {
                        this.status = failStatus(StatusErrors.NOT_FOUND_STATUS_ERROR)
                    }
                )
            }

            // 2. Create a new run record
            // TODO: Trigger scenario run via flow service instead of persisting
            val runId = createEntityId()

            // TODO: 3. Queue the scenario for execution (possibly via flow service)

            message.reply(
                runScenarioResponse {
                    this.status = successStatus()
                    this.id = runId
                }
            )
        } catch (e: Exception) {
            logError("Error running scenario", e)
            message.reply(
                runScenarioResponse {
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
        if (
            request.scenarioType ==
                metisloop.services.scenario.api.ScenarioType.SCENARIO_TYPE_UNSPECIFIED
        ) {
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

    private fun validateRunScenarioRequest(request: RunScenarioRequest): String? {
        if (request.scenarioId.isBlank()) {
            return "Scenario ID cannot be empty"
        }
        return null
    }
}
