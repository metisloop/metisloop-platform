package metisloop.services.interview.app.api.verticles

import com.google.protobuf.util.JsonFormat
import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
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

        // Store persona association in database
        val contextJson = JsonFormat.printer().print(request.context)
        personaDao.insert(
            sessionId = request.sessionId,
            personaId = request.personaId,
            contextData = contextJson,
        )

        logInfo("Added persona ${request.personaId} to session ${request.sessionId}")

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
