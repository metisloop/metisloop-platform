package metisloop.workflows.flows.interviewsession

import metisloop.workflow.flows.shared.FlowBuilder
import metisloop.workflow.flows.shared.FlowName
import metisloop.workflow.flows.shared.NodeContext
import metisloop.workflow.flows.shared.buildFlow
import metisloop.workflows.flows.interviewsession.commands.InterviewSessionCommands
import metisloop.workflows.flows.interviewsession.v1.InterviewSessionAggregate
import metisloop.workflows.flows.interviewsession.v1.InterviewSessionEvent
import metisloop.workflows.flows.interviewsession.v1.InterviewSessionInput

class InterviewSessionFlowBuilder(nodeContext: NodeContext) :
    FlowBuilder<InterviewSessionInput, InterviewSessionAggregate, InterviewSessionEvent> {

    private val commands = InterviewSessionCommands(nodeContext)

    companion object {
        // Node IDs for workflow steps
        private const val START_INTERVIEW_SESSION = "start-interview-session"
        private const val HANDLE_SESSION_INPUT = "handle-session-input"
        private const val SHUFFLE_PERSONA_RESPONSES = "shuffle-persona-responses"
        private const val GENERATE_NEXT_PERSONA_RESPONSE = "generate-next-persona-response"
        private const val FINISH_INTERVIEW_SESSION = "finish-interview-session"
    }

    override fun name() = FlowName.INTERVIEW_SESSION_V1

    override fun build() =
        buildFlow()
            .start(nodeId = START_INTERVIEW_SESSION) { commands.startInterviewSession() }
            .whileTrue({ it.sessionState.sessionActive }) { sessionLoop ->
                sessionLoop
                    .prompt(nodeId = HANDLE_SESSION_INPUT) { commands.handleSessionInput() }
                    // After receiving input, check if we need to shuffle personas for responses
                    .step(nodeId = SHUFFLE_PERSONA_RESPONSES) { commands.shufflePersonaResponses() }
                    // Check if we need to generate persona responses (after SendMessage)
                    .route({ it.hasPendingPersonaResponses() }) { messageRoute ->
                        messageRoute.whileTrue({ it.hasPendingPersonaResponses() }) { personaLoop ->
                            personaLoop.step(nodeId = GENERATE_NEXT_PERSONA_RESPONSE) {
                                commands.generateNextPersonaResponse()
                            }
                        }
                    }
            }
            .finish(nodeId = FINISH_INTERVIEW_SESSION) { commands.finishInterviewSession() }
            .build()
}

// Aggregate extension functions

internal fun InterviewSessionAggregate.hasPendingPersonaResponses(): Boolean {
    return sessionState.pendingPersonaResponsesCount > 0
}
