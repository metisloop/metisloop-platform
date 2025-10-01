package metisloop.workflows.flows.interviewsession.commands

import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflow.flows.shared.NodeContext
import metisloop.workflows.flows.interviewsession.v1.InterviewSessionAggregate
import metisloop.workflows.flows.interviewsession.v1.InterviewSessionEvent
import metisloop.workflows.flows.interviewsession.v1.InterviewSessionEventKt.userMessageReceived
import metisloop.workflows.flows.interviewsession.v1.interviewSessionEvent

class ShufflePersonaResponses(private val nodeContext: NodeContext) :
    StepNodeVerticle<InterviewSessionAggregate, InterviewSessionEvent>() {

    override fun onStep(aggregate: InterviewSessionAggregate): List<InterviewSessionEvent> =
        buildList {
            // Only shuffle if there's a current message being processed AND there are active
            // personas
            if (
                aggregate.sessionState.currentMessageBeingProcessed.isNotEmpty() &&
                    aggregate.activePersonasCount > 0
            ) {
                // Shuffle the persona IDs randomly to create the "living" effect
                val shuffledPersonaIds =
                    aggregate.activePersonasList.map { it.personaId }.shuffled()

                // Emit an event with the shuffled persona order
                add(
                    interviewSessionEvent {
                        this.userMessageReceived = userMessageReceived {
                            // Re-emit with shuffled persona IDs
                            this.userId = "" // Not needed for this update
                            this.message = aggregate.sessionState.currentMessageBeingProcessed
                            this.shuffledPersonaIds.addAll(shuffledPersonaIds)
                        }
                    }
                )
            }
            // If no message to process, this is a no-op (add empty event)
            else {
                add(interviewSessionEvent {})
            }
        }
}
