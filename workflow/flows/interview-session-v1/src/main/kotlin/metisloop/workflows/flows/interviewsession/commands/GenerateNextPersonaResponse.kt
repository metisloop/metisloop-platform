package metisloop.workflows.flows.interviewsession.commands

import java.time.OffsetDateTime
import metisloop.shared.lib.ext.asProtoTimestamp
import metisloop.workflow.domain.verticle.StepNodeVerticle
import metisloop.workflow.flows.shared.NodeContext
import metisloop.workflows.flows.interviewsession.v1.InterviewSessionAggregate
import metisloop.workflows.flows.interviewsession.v1.InterviewSessionEvent
import metisloop.workflows.flows.interviewsession.v1.InterviewSessionEventKt.allPersonasResponded
import metisloop.workflows.flows.interviewsession.v1.InterviewSessionEventKt.personaResponseGenerated
import metisloop.workflows.flows.interviewsession.v1.interviewSessionEvent

class GenerateNextPersonaResponse(private val nodeContext: NodeContext) :
    StepNodeVerticle<InterviewSessionAggregate, InterviewSessionEvent>() {

    companion object {
        private const val PERSONA_INSTRUCTIONS_TEMPLATE = "interview_persona_instructions.peb"
    }

    override fun onStep(aggregate: InterviewSessionAggregate): List<InterviewSessionEvent> =
        buildList {
            if (aggregate.sessionState.pendingPersonaResponsesCount == 0) {
                // No more personas to process
                return@buildList
            }

            // Get the next persona ID from the shuffled list (creating the "living" randomized
            // effect)
            val nextPersonaId = aggregate.sessionState.pendingPersonaResponsesList.first()

            // Find the persona details
            val persona =
                aggregate.activePersonasList.firstOrNull { it.personaId == nextPersonaId }
                    ?: run {
                        logWarn("Persona $nextPersonaId not found in active personas")
                        return@buildList
                    }

            // TODO: Implement actual LLM call with Model Service
            // For now, generate a placeholder response demonstrating the persona
            val personaResponse =
                generatePlaceholderResponse(
                    persona.name,
                    persona.description,
                    aggregate.sessionState.currentMessageBeingProcessed,
                    aggregate.chatHistoryCount,
                )

            // Emit persona response event
            add(
                interviewSessionEvent {
                    this.personaResponseGenerated = personaResponseGenerated {
                        this.personaId = nextPersonaId
                        this.message = personaResponse
                        this.generatedAt = OffsetDateTime.now().asProtoTimestamp()
                    }
                }
            )

            logInfo(
                "Persona ${persona.name} (${nextPersonaId}) responded: " +
                    "${personaResponse.take(50)}..."
            )

            // Check if this was the last persona - emit AllPersonasResponded event
            if (aggregate.sessionState.pendingPersonaResponsesCount == 1) {
                add(
                    interviewSessionEvent {
                        this.allPersonasResponded = allPersonasResponded {
                            this.originalMessage =
                                aggregate.sessionState.currentMessageBeingProcessed
                            this.totalResponses = aggregate.activePersonasCount
                            this.completedAt = OffsetDateTime.now().asProtoTimestamp()
                        }
                    }
                )

                logInfo(
                    "All ${aggregate.activePersonasCount} personas have responded to: " +
                        "'${aggregate.sessionState.currentMessageBeingProcessed}'"
                )
            }
        }

    private fun generatePlaceholderResponse(
        personaName: String,
        personaDescription: String,
        userMessage: String,
        chatHistoryCount: Int,
    ): String {
        // Generate a simple response that shows the persona is "alive" and responding
        // In production, this would call the Model Service with full context
        return "Hi! I'm $personaName. $personaDescription. " +
            "Regarding your message: '$userMessage' - " +
            "This is my response (message #${chatHistoryCount + 1} in our conversation)."
    }
}
