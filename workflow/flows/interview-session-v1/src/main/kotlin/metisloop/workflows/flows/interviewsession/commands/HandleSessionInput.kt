package metisloop.workflows.flows.interviewsession.commands

import java.time.OffsetDateTime
import metisloop.shared.lib.ext.asProtoTimestamp
import metisloop.workflow.domain.verticle.PromptNodeVerticle
import metisloop.workflow.flows.shared.NodeContext
import metisloop.workflows.flows.interviewsession.v1.*

class HandleSessionInput(private val nodeContext: NodeContext) :
    PromptNodeVerticle<InterviewSessionInput, InterviewSessionAggregate, InterviewSessionEvent>() {

    // Store aggregate for use in handlePromptResponse
    private var currentAggregate: InterviewSessionAggregate? = null

    override fun buildPromptEvent(aggregate: InterviewSessionAggregate): InterviewSessionEvent {
        // Store aggregate so we can access active personas in handlePromptResponse
        currentAggregate = aggregate
        // This is a placeholder event to signal that we're waiting for input
        // The actual input will be handled in handlePromptResponse
        return interviewSessionEvent {}
    }

    override fun handlePromptResponse(input: InterviewSessionInput): InterviewSessionEvent {
        return when {
            input.hasAddPersona() -> handleAddPersona(input.addPersona)
            input.hasRemovePersona() -> handleRemovePersona(input.removePersona)
            input.hasSendMessage() -> handleSendMessage(input.sendMessage)
            else -> interviewSessionEvent {} // No-op for unrecognized input
        }
    }

    private fun handleAddPersona(
        addPersona: InterviewSessionInput.AddPersonaInput
    ): InterviewSessionEvent = interviewSessionEvent {
        personaAdded =
            InterviewSessionEventKt.personaAdded {
                this.personaId = addPersona.personaId
                this.name = addPersona.context.name
                this.description = addPersona.context.description
                this.weights.addAll(
                    addPersona.context.weightsList.map { weight ->
                        InterviewSessionEventKt.personaWeight {
                            this.name = weight.name
                            this.description = weight.description
                            this.weight = weight.weight
                        }
                    }
                )
                this.attributes.addAll(
                    addPersona.context.attributesList.map { attr ->
                        InterviewSessionEventKt.attribute {
                            this.attribute = attr.attribute
                            this.weight = attr.weight
                        }
                    }
                )
                this.scenarioRunIds.addAll(addPersona.context.scenarioRunIdsList)
            }
    }

    private fun handleRemovePersona(
        removePersona: InterviewSessionInput.RemovePersonaInput
    ): InterviewSessionEvent = interviewSessionEvent {
        personaRemoved =
            InterviewSessionEventKt.personaRemoved {
                this.personaId = removePersona.personaId
                this.reason = "Removed by moderator"
            }
    }

    private fun handleSendMessage(
        sendMessage: InterviewSessionInput.SendMessageInput
    ): InterviewSessionEvent {
        // Get active persona IDs in natural order
        val personaIds = currentAggregate?.activePersonasList?.map { it.personaId } ?: emptyList()

        // Emit the user message event with persona IDs in natural order
        return interviewSessionEvent {
            userMessageReceived =
                InterviewSessionEventKt.userMessageReceived {
                    this.userId = sendMessage.userId
                    this.message = sendMessage.message
                    this.receivedAt = OffsetDateTime.now().asProtoTimestamp()
                    this.shuffledPersonaIds.addAll(personaIds)
                }
        }
    }
}
