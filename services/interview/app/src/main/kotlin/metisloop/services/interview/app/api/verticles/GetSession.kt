package metisloop.services.interview.app.api.verticles

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.services.interview.api.GetSessionRequest
import metisloop.services.interview.api.InterviewSessionKt.interviewer
import metisloop.services.interview.api.InterviewSessionKt.persona
import metisloop.services.interview.api.InterviewerRole
import metisloop.services.interview.api.getSessionResponse
import metisloop.services.interview.api.interviewSession
import metisloop.services.interview.api.personaContext
import metisloop.services.interview.app.InterviewConst
import metisloop.services.interview.app.InterviewContext
import metisloop.shared.lib.ext.asProtoTimestamp
import metisloop.shared.lib.ext.successStatus
import metisloop.shared.lib.lang.NotFoundException
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class GetSession(context: InterviewContext) : BaseVerticle() {

    private val sessionDao = context.daoFactory.createInterviewSessionDao()
    private val personaDao = context.daoFactory.createInterviewPersonaDao()

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(InterviewConst.VerticleAddress.GET_SESSION_ADDRESS)
    }

    @MessageHandler
    fun onGetSessionRequest(message: Message<GetSessionRequest>) {
        val request = message.body()
        logInfo("Received request to get interview session: ${request.sessionId}")

        val session =
            sessionDao.findBySessionId(request.sessionId)
                ?: throw NotFoundException("Interview session not found")

        val personas = personaDao.findBySessionId(request.sessionId)

        logInfo("Found interview session ${session.sessionId} with ${personas.size} personas")

        message.reply(
            getSessionResponse {
                this.status = successStatus()
                this.session = interviewSession {
                    this.id = session.sessionId!!
                    this.orgId = session.orgId!!
                    this.interviewers.add(
                        interviewer {
                            this.userId = session.moderatorId!!
                            this.role = InterviewerRole.INTERVIEWER_ROLE_MODERATOR
                        }
                    )
                    this.personas.addAll(
                        personas.map { p ->
                            persona {
                                this.personaId = p.personaId!!
                                // TODO: Parse context_data JSON to PersonaContext
                                this.context = personaContext {}
                            }
                        }
                    )
                    this.createdAt = session.createdAt!!.asProtoTimestamp()
                    this.updatedAt = session.updatedAt!!.asProtoTimestamp()
                }
            }
        )
    }
}
