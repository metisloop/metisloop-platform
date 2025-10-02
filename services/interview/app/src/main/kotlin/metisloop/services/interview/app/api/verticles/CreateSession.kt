package metisloop.services.interview.app.api.verticles

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.services.flow.api.StartFlowRunRequestKt.flowRunOptions
import metisloop.services.interview.api.CreateSessionRequest
import metisloop.services.interview.api.InterviewSessionKt.interviewer
import metisloop.services.interview.api.InterviewerRole
import metisloop.services.interview.api.createSessionResponse
import metisloop.services.interview.api.interviewSession
import metisloop.services.interview.app.InterviewConst
import metisloop.services.interview.app.InterviewContext
import metisloop.shared.lib.createUUID
import metisloop.shared.lib.ext.successStatus
import metisloop.shared.lib.lang.ValidationException
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler
import metisloop.workflow.flows.shared.FlowName
import metisloop.workflows.flows.interviewsession.v1.InterviewSessionInputKt.initialInput
import metisloop.workflows.flows.interviewsession.v1.interviewSessionInput

@Suppress("unused")
class CreateSession(context: InterviewContext) : BaseVerticle() {

    private val sessionDao = context.daoFactory.createInterviewSessionDao()
    private val flowService = context.flowServiceClient.service()

    override fun resolveAddresses(config: JsonObject) = buildList {
        add(InterviewConst.VerticleAddress.CREATE_SESSION_ADDRESS)
    }

    @MessageHandler
    fun onCreateSessionRequest(message: Message<CreateSessionRequest>) {
        val request = message.body()
        logInfo("Received request to create interview session: $request")

        val validationError = validateCreateSessionRequest(request)
        if (validationError != null) {
            throw ValidationException(validationError)
        }

        val sessionId = createUUID()

        // Create flow input
        val flowInput = interviewSessionInput {
            initial = initialInput {
                orgId = request.orgId
                moderatorId = request.moderatorId
            }
        }

        // Create and run flow
        val flowId = flowService.createFlow(FlowName.INTERVIEW_SESSION_V1, flowInput)
        val flowRunId =
            flowService.runFlow(
                flowId,
                flowRunOptions {
                    this.ref = sessionId
                    this.enableHibernation = true
                },
            )

        // Store session in database
        sessionDao.insert(
            orgId = request.orgId,
            sessionId = sessionId,
            flowId = flowId,
            flowRunId = flowRunId,
            moderatorId = request.moderatorId,
        )

        logInfo("Created interview session $sessionId with flow run $flowRunId")
        notifySlack("Interview Session Created: $sessionId", ":busts_in_silhouette:")

        message.reply(
            createSessionResponse {
                this.status = successStatus()
                this.session = interviewSession {
                    this.id = sessionId
                    this.orgId = request.orgId
                    this.interviewers.add(
                        interviewer {
                            this.userId = request.moderatorId
                            this.role = InterviewerRole.INTERVIEWER_ROLE_MODERATOR
                        }
                    )
                }
            }
        )
    }

    private fun validateCreateSessionRequest(request: CreateSessionRequest): String? {
        if (request.orgId.isBlank()) {
            return "Organization ID cannot be empty"
        }
        if (request.moderatorId.isBlank()) {
            return "Moderator ID cannot be empty"
        }
        return null
    }
}
