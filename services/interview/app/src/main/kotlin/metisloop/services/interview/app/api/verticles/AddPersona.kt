package metisloop.services.interview.app.api.verticles

import com.google.protobuf.util.JsonFormat
import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.runBlocking
import metisloop.services.flow.api.observer.FlowEventsObserver
import metisloop.services.interview.api.AddPersonaRequest
import metisloop.services.interview.api.addPersonaResponse
import metisloop.services.interview.api.interviewSession
import metisloop.services.interview.app.InterviewConst
import metisloop.services.interview.app.InterviewContext
import metisloop.shared.lib.ext.successStatus
import metisloop.shared.lib.lang.NotFoundException
import metisloop.shared.lib.lang.ValidationException
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler
import metisloop.workflows.flows.interviewsession.v1.InterviewSessionEvent
import metisloop.workflows.flows.interviewsession.v1.InterviewSessionInputKt.addPersonaInput
import metisloop.workflows.flows.interviewsession.v1.InterviewSessionInputKt.personaContext
import metisloop.workflows.flows.interviewsession.v1.interviewSessionInput

@Suppress("unused")
class AddPersona(context: InterviewContext) : BaseVerticle() {

    private val sessionDao = context.daoFactory.createInterviewSessionDao()
    private val personaDao = context.daoFactory.createInterviewPersonaDao()
    private val flowService = context.flowServiceClient.service()

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(InterviewConst.VerticleAddress.ADD_PERSONA_ADDRESS)
    }

    @MessageHandler
    fun onAddPersonaRequest(message: Message<AddPersonaRequest>) {
        val request = message.body()
        logInfo("Received request to add persona: $request")

        val validationError = validateAddPersonaRequest(request)
        if (validationError != null) {
            throw ValidationException(validationError)
        }

        val session =
            sessionDao.findBySessionId(request.sessionId)
                ?: throw NotFoundException("Interview session not found")

        // Check if session has an active flow run
        val flowRunId =
            session.flowRunId ?: throw ValidationException("Interview session has no active flow")

        // Stream flow to check if we can accept input
        runBlocking {
            val flowObserver = FlowEventsObserver(InterviewSessionEvent.parser())
            flowService.streamFlow(flowRunId, flowObserver.observe())

            // Poll through all existing lifecycle events to find the last one
            val lifecycleEvents = mutableListOf<metisloop.workflow.domain.LifecycleEvent>()
            var keepPolling = true

            try {
                while (keepPolling) {
                    val lifecycleEvent = flowObserver.pollLifecycleUntil(1.seconds) { true }
                    lifecycleEvents.add(lifecycleEvent)
                }
            } catch (e: IllegalStateException) {
                // No more lifecycle events - this is expected
                logInfo("Finished polling lifecycle events, found ${lifecycleEvents.size} events")
            }

            // Check if the last lifecycle event is hasNodeInputRequested
            val lastLifecycleEvent = lifecycleEvents.lastOrNull()

            if (lastLifecycleEvent == null || !lastLifecycleEvent.hasNodeInputRequested()) {
                flowObserver.close()
                throw ValidationException("Session is not ready to accept persona additions")
            }

            // Get the input ID and submit the add persona input
            val inputId = lastLifecycleEvent.nodeInputRequested.inputId

            // Store persona association in database
            val contextJson = JsonFormat.printer().print(request.context)
            personaDao.insert(
                sessionId = request.sessionId,
                personaId = request.personaId,
                contextData = contextJson,
            )

            // Submit the add persona input to the flow
            flowService.submitInput(
                flowRunId,
                inputId,
                interviewSessionInput {
                    this.addPersona = addPersonaInput {
                        this.personaId = request.personaId
                        this.context = personaContext {
                            this.scenarioRunIds.addAll(request.context.scenarioRunIdsList)
                        }
                    }
                },
            )

            flowObserver.close()

            logInfo("Added persona ${request.personaId} to session ${request.sessionId}")
        }

        message.reply(
            addPersonaResponse {
                this.status = successStatus()
                this.session = interviewSession {
                    this.id = session.sessionId!!
                    this.orgId = session.orgId!!
                }
            }
        )
    }

    private fun validateAddPersonaRequest(request: AddPersonaRequest): String? {
        if (request.sessionId.isBlank()) {
            return "Session ID cannot be empty"
        }
        if (request.personaId.isBlank()) {
            return "Persona ID cannot be empty"
        }
        return null
    }
}
