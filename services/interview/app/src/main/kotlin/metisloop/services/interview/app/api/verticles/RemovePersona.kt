package metisloop.services.interview.app.api.verticles

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import kotlinx.coroutines.runBlocking
import metisloop.services.flow.api.poller.FlowInputPoller
import metisloop.services.interview.api.RemovePersonaRequest
import metisloop.services.interview.api.interviewSession
import metisloop.services.interview.api.removePersonaResponse
import metisloop.services.interview.app.InterviewConst
import metisloop.services.interview.app.InterviewContext
import metisloop.shared.lib.ext.successStatus
import metisloop.shared.lib.lang.NotFoundException
import metisloop.shared.lib.lang.ValidationException
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler
import metisloop.workflows.flows.interviewsession.v1.InterviewSessionInputKt.removePersonaInput
import metisloop.workflows.flows.interviewsession.v1.interviewSessionInput

@Suppress("unused")
class RemovePersona(context: InterviewContext) : BaseVerticle() {

    private val sessionDao = context.daoFactory.createInterviewSessionDao()
    private val personaDao = context.daoFactory.createInterviewPersonaDao()
    private val flowService = context.flowServiceClient.service()

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(InterviewConst.VerticleAddress.REMOVE_PERSONA_ADDRESS)
    }

    @MessageHandler
    fun onRemovePersonaRequest(message: Message<RemovePersonaRequest>) {
        val request = message.body()
        logInfo("Received request to remove persona: $request")

        val validationError = validateRemovePersonaRequest(request)
        if (validationError != null) {
            throw ValidationException(validationError)
        }

        val session =
            sessionDao.findBySessionId(request.sessionId)
                ?: throw NotFoundException("Interview session not found")

        // Check if session has an active flow run
        val flowRunId =
            session.flowRunId ?: throw ValidationException("Interview session has no active flow")

        // Poll for the latest lifecycle event to check if flow is ready for input
        runBlocking {
            val poller = FlowInputPoller(flowService)
            val result = poller.pollForInputReadiness(flowRunId)

            val inputId =
                when (result) {
                    is FlowInputPoller.InputReadyResult.Ready -> result.inputId
                    is FlowInputPoller.InputReadyResult.NotReady ->
                        throw ValidationException(
                            "Session is not ready to accept persona removal: ${result.reason}"
                        )
                }

            // Remove persona association from database
            personaDao.deleteBySessionIdAndPersonaId(request.sessionId, request.personaId)

            // Submit the remove persona input to the flow
            flowService.submitInput(
                flowRunId,
                inputId,
                interviewSessionInput {
                    this.removePersona = removePersonaInput { this.personaId = request.personaId }
                },
            )

            logInfo("Removed persona ${request.personaId} from session ${request.sessionId}")
            notifySlack(
                "Persona ${request.personaId} removed from session ${request.sessionId}",
                ":heavy_minus_sign:",
            )
        }

        message.reply(
            removePersonaResponse {
                this.status = successStatus()
                this.session = interviewSession {
                    this.id = session.sessionId!!
                    this.orgId = session.orgId!!
                }
            }
        )
    }

    private fun validateRemovePersonaRequest(request: RemovePersonaRequest): String? {
        if (request.sessionId.isBlank()) {
            return "Session ID cannot be empty"
        }
        if (request.personaId.isBlank()) {
            return "Persona ID cannot be empty"
        }
        return null
    }
}
