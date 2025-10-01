package metisloop.workflows.flows.interviewsession

import metisloop.shared.lib.ext.unpack
import metisloop.shared.proto.ProtoBytes
import metisloop.workflow.flows.shared.FlowDomain
import metisloop.workflow.flows.shared.FlowName
import metisloop.workflows.flows.interviewsession.v1.*

class InterviewSessionFlowDomain :
    FlowDomain<InterviewSessionInput, InterviewSessionAggregate, InterviewSessionEvent> {

    override fun workflowName() = FlowName.INTERVIEW_SESSION_V1

    override fun unpackInput(envelope: ProtoBytes) = envelope.unpack(InterviewSessionInput.parser())

    override fun unpackAggregate(envelope: ProtoBytes) =
        envelope.unpack(InterviewSessionAggregate.parser())

    override fun unpackEvent(envelope: ProtoBytes) = envelope.unpack(InterviewSessionEvent.parser())

    override fun createEmptyAggregate(): InterviewSessionAggregate = interviewSessionAggregate {}

    override fun applyEvent(
        aggregate: InterviewSessionAggregate,
        event: InterviewSessionEvent,
    ): InterviewSessionAggregate {
        return when {
            event.hasSessionStarted() -> apply(aggregate, event.sessionStarted)
            event.hasPersonaAdded() -> apply(aggregate, event.personaAdded)
            event.hasPersonaRemoved() -> apply(aggregate, event.personaRemoved)
            event.hasUserMessageReceived() -> apply(aggregate, event.userMessageReceived)
            event.hasPersonaResponseGenerated() -> apply(aggregate, event.personaResponseGenerated)
            event.hasAllPersonasResponded() -> apply(aggregate, event.allPersonasResponded)
            event.hasSessionEnded() -> apply(aggregate, event.sessionEnded)
            else -> aggregate
        }
    }

    private fun apply(
        aggregate: InterviewSessionAggregate,
        event: InterviewSessionEvent.SessionStarted,
    ): InterviewSessionAggregate = interviewSessionAggregate {
        this.sessionInfo =
            InterviewSessionAggregateKt.sessionInfo {
                this.sessionId = event.sessionId
                this.orgId = event.orgId
                this.moderatorId = event.moderatorId
                this.createdAt = event.createdAt
            }
        this.sessionState = InterviewSessionAggregateKt.sessionState { this.sessionActive = true }
    }

    private fun apply(
        aggregate: InterviewSessionAggregate,
        event: InterviewSessionEvent.PersonaAdded,
    ): InterviewSessionAggregate =
        aggregate.copy {
            this.activePersonas.add(
                InterviewSessionAggregateKt.activePersona {
                    this.personaId = event.personaId
                    this.name = event.name
                    this.description = event.description
                    this.weights.addAll(
                        event.weightsList.map { weight ->
                            InterviewSessionAggregateKt.personaWeight {
                                this.name = weight.name
                                this.description = weight.description
                                this.weight = weight.weight
                            }
                        }
                    )
                    this.attributes.addAll(
                        event.attributesList.map { attr ->
                            InterviewSessionAggregateKt.attribute {
                                this.attribute = attr.attribute
                                this.weight = attr.weight
                            }
                        }
                    )
                    this.scenarioRunIds.addAll(event.scenarioRunIdsList)
                }
            )
        }

    private fun apply(
        aggregate: InterviewSessionAggregate,
        event: InterviewSessionEvent.PersonaRemoved,
    ): InterviewSessionAggregate =
        aggregate.copy {
            this.activePersonas.clear()
            this.activePersonas.addAll(
                aggregate.activePersonasList.filter { it.personaId != event.personaId }
            )
        }

    private fun apply(
        aggregate: InterviewSessionAggregate,
        event: InterviewSessionEvent.UserMessageReceived,
    ): InterviewSessionAggregate =
        aggregate.copy {
            // Add user message to chat history
            this.chatHistory.add(
                InterviewSessionAggregateKt.chatMessage {
                    this.userId = event.userId
                    this.message = event.message
                    this.sentAt = event.receivedAt
                }
            )

            // Update session state with shuffled persona IDs for responses
            this.sessionState =
                aggregate.sessionState.copy {
                    this.pendingPersonaResponses.clear()
                    this.pendingPersonaResponses.addAll(event.shuffledPersonaIdsList)
                    this.currentMessageBeingProcessed = event.message
                }
        }

    private fun apply(
        aggregate: InterviewSessionAggregate,
        event: InterviewSessionEvent.PersonaResponseGenerated,
    ): InterviewSessionAggregate =
        aggregate.copy {
            // Add persona response to chat history
            this.chatHistory.add(
                InterviewSessionAggregateKt.chatMessage {
                    this.personaId = event.personaId
                    this.message = event.message
                    this.sentAt = event.generatedAt
                }
            )

            // Remove this persona from pending responses
            this.sessionState =
                aggregate.sessionState.copy {
                    this.pendingPersonaResponses.clear()
                    this.pendingPersonaResponses.addAll(
                        aggregate.sessionState.pendingPersonaResponsesList.filter {
                            it != event.personaId
                        }
                    )
                }
        }

    private fun apply(
        aggregate: InterviewSessionAggregate,
        event: InterviewSessionEvent.AllPersonasResponded,
    ): InterviewSessionAggregate =
        aggregate.copy {
            this.sessionState =
                aggregate.sessionState.copy {
                    this.pendingPersonaResponses.clear()
                    this.currentMessageBeingProcessed = ""
                }
        }

    private fun apply(
        aggregate: InterviewSessionAggregate,
        event: InterviewSessionEvent.SessionEnded,
    ): InterviewSessionAggregate =
        aggregate.copy {
            this.sessionState = aggregate.sessionState.copy { this.sessionActive = false }
        }
}
