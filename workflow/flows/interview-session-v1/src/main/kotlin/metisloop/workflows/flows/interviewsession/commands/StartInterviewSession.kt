package metisloop.workflows.flows.interviewsession.commands

import java.time.OffsetDateTime
import java.util.UUID
import metisloop.shared.lib.ext.asProtoTimestamp
import metisloop.workflow.domain.verticle.StartNodeVerticle
import metisloop.workflow.flows.shared.NodeContext
import metisloop.workflows.flows.interviewsession.v1.InterviewSessionEvent
import metisloop.workflows.flows.interviewsession.v1.InterviewSessionEventKt.sessionStarted
import metisloop.workflows.flows.interviewsession.v1.InterviewSessionInput
import metisloop.workflows.flows.interviewsession.v1.interviewSessionEvent

class StartInterviewSession(private val nodeContext: NodeContext) :
    StartNodeVerticle<InterviewSessionInput, InterviewSessionEvent>() {

    override fun onStart(input: InterviewSessionInput): List<InterviewSessionEvent> = buildList {
        when {
            input.hasInitial() -> {
                val sessionId = UUID.randomUUID().toString()
                add(
                    interviewSessionEvent {
                        sessionStarted = sessionStarted {
                            this.sessionId = sessionId
                            this.orgId = input.initial.orgId
                            this.moderatorId = input.initial.moderatorId
                            this.createdAt = OffsetDateTime.now().asProtoTimestamp()
                        }
                    }
                )
            }
            else -> error("InitialInput must be provided to start interview session")
        }
    }
}
