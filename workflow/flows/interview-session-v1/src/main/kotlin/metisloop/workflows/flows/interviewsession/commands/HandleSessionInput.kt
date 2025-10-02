package metisloop.workflows.flows.interviewsession.commands

import java.time.OffsetDateTime
import metisloop.shared.lib.ext.asProtoTimestamp
import metisloop.workflow.domain.verticle.InputNodeVerticle
import metisloop.workflow.flows.shared.NodeContext
import metisloop.workflows.flows.interviewsession.v1.*

class HandleSessionInput(private val nodeContext: NodeContext) :
    InputNodeVerticle<InterviewSessionInput, InterviewSessionAggregate, InterviewSessionEvent>() {

    override fun buildInputEvent(aggregate: InterviewSessionAggregate): InterviewSessionEvent {
        return interviewSessionEvent {
            awaitingInput =
                InterviewSessionEventKt.awaitingInput {
                    this.sessionId = aggregate.sessionInfo.sessionId
                }
        }
    }

    override fun handleInputResponse(
        aggregate: InterviewSessionAggregate,
        input: InterviewSessionInput,
    ): InterviewSessionEvent {
        return when {
            input.hasAddPersona() -> handleAddPersona(input.addPersona)
            input.hasRemovePersona() -> handleRemovePersona(input.removePersona)
            input.hasSendMessage() -> handleSendMessage(aggregate, input.sendMessage)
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
        aggregate: InterviewSessionAggregate,
        sendMessage: InterviewSessionInput.SendMessageInput,
    ): InterviewSessionEvent {
        // Get active persona IDs in natural order
        val personaIds = aggregate.activePersonasList.map { it.personaId }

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
