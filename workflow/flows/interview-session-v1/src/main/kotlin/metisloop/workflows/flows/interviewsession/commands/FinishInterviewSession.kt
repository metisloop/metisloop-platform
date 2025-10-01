package metisloop.workflows.flows.interviewsession.commands

import java.time.OffsetDateTime
import metisloop.shared.lib.ext.asProtoTimestamp
import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflow.flows.shared.NodeContext
import metisloop.workflows.flows.interviewsession.v1.InterviewSessionAggregate
import metisloop.workflows.flows.interviewsession.v1.InterviewSessionEvent
import metisloop.workflows.flows.interviewsession.v1.InterviewSessionEventKt.sessionEnded
import metisloop.workflows.flows.interviewsession.v1.interviewSessionEvent

class FinishInterviewSession(private val nodeContext: NodeContext) :
    StepNodeVerticle<InterviewSessionAggregate, InterviewSessionEvent>() {

    override fun onStep(aggregate: InterviewSessionAggregate): List<InterviewSessionEvent> =
        buildList {
            // Count total messages and persona responses
            val totalMessages = aggregate.chatHistoryCount
            val totalPersonaResponses = aggregate.chatHistoryList.count { it.hasPersonaId() }

            add(
                interviewSessionEvent {
                    this.sessionEnded = sessionEnded {
                        this.sessionId = aggregate.sessionInfo.sessionId
                        this.totalMessages = totalMessages
                        this.totalPersonaResponses = totalPersonaResponses
                        this.endedAt = OffsetDateTime.now().asProtoTimestamp()
                    }
                }
            )

            logInfo(
                "Interview session ${aggregate.sessionInfo.sessionId} completed. " +
                    "Total messages: $totalMessages, Persona responses: $totalPersonaResponses"
            )
        }
}
