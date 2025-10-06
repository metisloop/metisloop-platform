package metisloop.services.scenario.app.api.verticles

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.services.flow.api.StartFlowRunRequestKt.flowRunOptions
import metisloop.services.persona.api.getPersonaPromptRequest
import metisloop.services.scenario.api.RunScenarioRequest
import metisloop.services.scenario.api.runScenarioResponse
import metisloop.services.scenario.app.ScenarioConst
import metisloop.services.scenario.app.ScenarioContext
import metisloop.services.scenario.db.tables.records.ScenarioObjectivesRecord
import metisloop.shared.lib.createUUID
import metisloop.shared.lib.ext.successStatus
import metisloop.shared.lib.lang.NotFoundException
import metisloop.shared.lib.lang.ValidationException
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler
import metisloop.workflow.flows.shared.FlowName
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerInputKt.inputObjective
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerInputKt.inputPersona
import metisloop.workflows.flows.scenariorunner.v1.ScenarioRunnerInputKt.scenarioInput
import metisloop.workflows.flows.scenariorunner.v1.scenarioRunnerInput

@Suppress("unused")
class RunScenario(context: ScenarioContext) : BaseVerticle() {

    private val scenarioDao = context.daoFactory.createScenarioDao()
    private val objectivesDao = context.daoFactory.createObjectivesDao()

    private val scenarioRunDao = context.daoFactory.createScenarioRunsDao()
    private val transactionManager = context.daoFactory.createTransactionManager()

    private val flowService = context.flowServiceClient.service()
    private val personaService = context.personaServiceClient

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(ScenarioConst.VerticleAddress.RUN_SCENARIO_ADDRESS)
    }

    @MessageHandler
    fun onRunScenarioRequest(message: Message<RunScenarioRequest>) {
        val busHeaders = message.headers()
        val request = message.body()
        logInfo("Received request to run scenario: $request")

        val validationError = validateRunScenarioRequest(request)
        if (validationError != null) {
            throw ValidationException(validationError)
        }

        val scenario =
            scenarioDao.findByScenarioId(request.scenarioId)
                ?: throw NotFoundException("Scenario not found")

        val objectives = objectivesDao.findByScenarioId(scenario.scenarioId!!)

        if (objectives.isEmpty()) {
            throw ValidationException("No Objectives found for scenario")
        }

        val personaPromptResponse =
            personaService.getPersonaPrompt(
                busHeaders,
                getPersonaPromptRequest { id = request.personaId },
            )
        if (!personaPromptResponse.hasPrompt()) {
            throw ValidationException("Persona prompt not found")
        }
        val personaPrompt = personaPromptResponse.prompt

        logInfo(
            "Found scenario ${scenario.name} for id ${scenario.scenarioId} with persona id ${request.personaId}"
        )
        val scenarioRunId = createUUID()

        val flowId =
            flowService.createFlow(
                FlowName.SCENARIO_RUNNER_V1,
                buildFlowInput(
                    scenario.name!!,
                    scenario.description!!,
                    personaPrompt,
                    objectives,
                    scenario.initialUrl!!,
                ),
            )

        val flowRunId = flowService.runFlow(flowId, flowRunOptions { ref = request.scenarioId })

        scenarioRunDao.insert(
            scenario.scenarioId!!,
            request.personaId,
            scenarioRunId,
            flowId,
            flowRunId,
        )
        logInfo("Inserted new scenario run with id $scenarioRunId linked to flowRunId: $flowRunId")

        notifySlack("Created new scenario run for '${scenario.name}'", ":runner: ")

        message.reply(
            runScenarioResponse {
                this.status = successStatus()
                this.id = scenarioRunId
            }
        )
    }

    private fun buildFlowInput(
        scenarioName: String,
        scenarioDescription: String,
        personaPrompt: String,
        objectives: List<ScenarioObjectivesRecord>,
        initialUrl: String,
    ) = scenarioRunnerInput {
        this.scenarioInput = scenarioInput {
            this.name = name
            this.description = description
            this.persona = inputPersona { this.personaPrompt = personaPrompt }
            this.initialUrl = initialUrl
            this.objectives.addAll(
                objectives.map { obj ->
                    inputObjective {
                        this.id = obj.objectiveId!!
                        this.goal = obj.objectiveGoal!!
                        this.assertion = obj.objectiveAssertion!!
                    }
                }
            )
        }
    }

    private fun validateRunScenarioRequest(request: RunScenarioRequest): String? {
        if (request.scenarioId.isBlank()) {
            return "Scenario ID cannot be empty"
        }
        if (request.personaId.isBlank()) {
            return "Persona ID cannot be empty"
        }

        return null
    }
}
