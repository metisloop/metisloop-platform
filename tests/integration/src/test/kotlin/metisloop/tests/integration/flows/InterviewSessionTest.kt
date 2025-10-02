package metisloop.tests.integration.flows

import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import metisloop.services.flow.api.StartFlowRunRequestKt.flowRunOptions
import metisloop.services.flow.api.observer.FlowEventsObserver
import metisloop.test.shared.createDbConfigStore
import metisloop.test.shared.testSafely
import metisloop.workflow.flows.shared.FlowName
import metisloop.workflows.flows.interviewsession.v1.InterviewSessionEvent
import metisloop.workflows.flows.interviewsession.v1.InterviewSessionInputKt.addPersonaInput
import metisloop.workflows.flows.interviewsession.v1.InterviewSessionInputKt.attribute
import metisloop.workflows.flows.interviewsession.v1.InterviewSessionInputKt.initialInput
import metisloop.workflows.flows.interviewsession.v1.InterviewSessionInputKt.personaContext
import metisloop.workflows.flows.interviewsession.v1.InterviewSessionInputKt.personaWeight
import metisloop.workflows.flows.interviewsession.v1.InterviewSessionInputKt.removePersonaInput
import metisloop.workflows.flows.interviewsession.v1.InterviewSessionInputKt.sendMessageInput
import metisloop.workflows.flows.interviewsession.v1.interviewSessionInput
import org.junit.jupiter.api.Test

class InterviewSessionTest {

    @Test
    fun testInterviewSessionWithMultiplePersonas() = testSafely { testHarness ->
        val dbCredentials = testHarness.startDatabase()

        testHarness.startFlowService(
            metisloop.test.shared.FLOW_SERVICE_PORT,
            createDbConfigStore(dbCredentials),
        )

        testHarness.startMockModelService()

        val flowService = testHarness.createFlowServiceClient().service()

        val flowObserver = FlowEventsObserver(InterviewSessionEvent.parser())

        // Create and start the interview session
        val runId =
            flowService.createAndRunFlow(
                FlowName.INTERVIEW_SESSION_V1,
                interviewSessionInput {
                    this.initial = initialInput {
                        this.orgId = "test-org"
                        this.moderatorId = "moderator-1"
                    }
                },
                flowObserver.observe(),
                flowRunOptions { this.enableHibernation = true },
            )

        // Wait for session to start
        flowObserver.pollFlowUntil(5.seconds) { it.hasSessionStarted() }

        flowObserver.pollFlowUntil(5.seconds) { it.hasAwaitingInput() }

        // Wait for first input request and get the input ID
        val inputId1 = flowObserver.pollLifecycleUntil { it.hasNodeInputRequested() }

        flowObserver.pollLifecycleUntil(5.seconds) { it.hasFlowSuspended() }

        // Add first persona
        flowService.submitInput(
            runId,
            inputId1.nodeInputRequested.inputId,
            interviewSessionInput {
                this.addPersona = addPersonaInput {
                    this.personaId = "persona-1"
                    this.context =
                        createPersonaContext(
                            "Tech Lead",
                            "A highly technical engineering leader focused on architecture",
                        )
                }
            },
        )

        flowObserver.pollLifecycleUntil(5.seconds) { it.hasFlowResumed() }

        // Wait for persona added event
        flowObserver.pollFlowUntil(5.seconds) { it.hasPersonaAdded() }

        flowObserver.pollFlowUntil(5.seconds) { it.hasAwaitingInput() }

        // Wait for next input request
        val inputId2 = flowObserver.pollLifecycleUntil { it.hasNodeInputRequested() }

        flowObserver.pollLifecycleUntil(5.seconds) { it.hasFlowSuspended() }

        // Add second persona
        flowService.submitInput(
            runId,
            inputId2.nodeInputRequested.inputId,
            interviewSessionInput {
                this.addPersona = addPersonaInput {
                    this.personaId = "persona-2"
                    this.context =
                        createPersonaContext(
                            "Product Manager",
                            "User-focused PM who prioritizes customer needs",
                        )
                }
            },
        )

        flowObserver.pollFlowUntil(5.seconds) { it.hasPersonaAdded() }

        flowObserver.pollFlowUntil(5.seconds) { it.hasAwaitingInput() }

        // Wait for next input request
        val inputId3 = flowObserver.pollLifecycleUntil { it.hasNodeInputRequested() }

        flowObserver.pollLifecycleUntil(5.seconds) { it.hasFlowSuspended() }

        // Add third persona
        flowService.submitInput(
            runId,
            inputId3.nodeInputRequested.inputId,
            interviewSessionInput {
                this.addPersona = addPersonaInput {
                    this.personaId = "persona-3"
                    this.context =
                        createPersonaContext(
                            "UX Designer",
                            "Creative designer passionate about user experience",
                        )
                }
            },
        )

        flowObserver.pollFlowUntil(5.seconds) { it.hasPersonaAdded() }

        flowObserver.pollFlowUntil(5.seconds) { it.hasAwaitingInput() }

        // Wait for next input request
        val inputId4 = flowObserver.pollLifecycleUntil { it.hasNodeInputRequested() }

        flowObserver.pollLifecycleUntil(5.seconds) { it.hasFlowSuspended() }

        // Send first user message
        flowService.submitInput(
            runId,
            inputId4.nodeInputRequested.inputId,
            interviewSessionInput {
                this.sendMessage = sendMessageInput {
                    this.userId = "moderator-1"
                    this.message = "What are your thoughts on our new feature?"
                }
            },
        )

        // Wait for user message received
        flowObserver.pollFlowUntil(5.seconds) { it.hasUserMessageReceived() }

        // Collect persona responses for first message
        val firstMessageResponses = mutableListOf<String>()
        repeat(3) {
            val event = flowObserver.pollFlowUntil(10.seconds) { it.hasPersonaResponseGenerated() }
            firstMessageResponses.add(event!!.personaResponseGenerated.personaId)
        }

        // Verify all 3 personas responded
        assertEquals(3, firstMessageResponses.size, "All 3 personas should respond")
        assertTrue(
            firstMessageResponses.containsAll(listOf("persona-1", "persona-2", "persona-3")),
            "Should have responses from all personas",
        )

        flowObserver.pollFlowUntil(5.seconds) { it.hasAwaitingInput() }

        // Wait for next input request
        val inputId5 = flowObserver.pollLifecycleUntil { it.hasNodeInputRequested() }

        flowObserver.pollLifecycleUntil(5.seconds) { it.hasFlowSuspended() }

        // Send second user message
        flowService.submitInput(
            runId,
            inputId5.nodeInputRequested.inputId,
            interviewSessionInput {
                this.sendMessage = sendMessageInput {
                    this.userId = "moderator-1"
                    this.message = "How would you approach the technical implementation?"
                }
            },
        )

        flowObserver.pollFlowUntil(5.seconds) { it.hasUserMessageReceived() }

        // Collect persona responses for second message
        val secondMessageResponses = mutableListOf<String>()
        repeat(3) {
            val event = flowObserver.pollFlowUntil(10.seconds) { it.hasPersonaResponseGenerated() }
            secondMessageResponses.add(event!!.personaResponseGenerated.personaId)
        }

        // Verify all 3 personas responded again
        assertEquals(
            3,
            secondMessageResponses.size,
            "All 3 personas should respond to second message",
        )

        flowObserver.pollFlowUntil(5.seconds) { it.hasAwaitingInput() }

        // Wait for next input request
        val inputId6 = flowObserver.pollLifecycleUntil { it.hasNodeInputRequested() }

        flowObserver.pollLifecycleUntil(5.seconds) { it.hasFlowSuspended() }

        // Remove one persona
        flowService.submitInput(
            runId,
            inputId6.nodeInputRequested.inputId,
            interviewSessionInput {
                this.removePersona = removePersonaInput { this.personaId = "persona-2" }
            },
        )

        flowObserver.pollFlowUntil(5.seconds) { it.hasPersonaRemoved() }

        // Wait for next input request
        val inputId7 = flowObserver.pollLifecycleUntil { it.hasNodeInputRequested() }

        flowObserver.pollLifecycleUntil(5.seconds) { it.hasFlowSuspended() }

        // Send third message (should only get 2 responses now)
        flowService.submitInput(
            runId,
            inputId7.nodeInputRequested.inputId,
            interviewSessionInput {
                this.sendMessage = sendMessageInput {
                    this.userId = "moderator-1"
                    this.message = "Final thoughts?"
                }
            },
        )

        flowObserver.pollFlowUntil(5.seconds) { it.hasUserMessageReceived() }

        // Collect persona responses for third message
        val thirdMessageResponses = mutableListOf<String>()
        repeat(2) { // Only 2 personas left
            val event = flowObserver.pollFlowUntil(10.seconds) { it.hasPersonaResponseGenerated() }
            thirdMessageResponses.add(event!!.personaResponseGenerated.personaId)
        }

        // Verify only 2 personas responded after removal
        assertEquals(2, thirdMessageResponses.size, "Only 2 personas should respond after removal")
        assertTrue(
            !thirdMessageResponses.contains("persona-2"),
            "Removed persona should not respond",
        )
        assertTrue(
            thirdMessageResponses.containsAll(listOf("persona-1", "persona-3")),
            "Should have responses from remaining personas",
        )

        // Verify complete event flow
        val allEvents = flowObserver.flowEvents()
        assertTrue(allEvents.size >= 12, "Should have sufficient events for complete session")

        // Verify event sequence
        assertTrue(allEvents.first().hasSessionStarted(), "Should start with SessionStarted")
        assertEquals(
            3,
            allEvents.count { it.hasPersonaAdded() },
            "Should have 3 PersonaAdded events",
        )
        assertEquals(
            3,
            allEvents.count { it.hasUserMessageReceived() },
            "Should have 3 user messages",
        )
        assertEquals(
            8,
            allEvents.count { it.hasPersonaResponseGenerated() },
            "Should have 8 total persona responses (3+3+2)",
        )
        assertEquals(
            1,
            allEvents.count { it.hasPersonaRemoved() },
            "Should have 1 PersonaRemoved event",
        )
    }

    private fun createPersonaContext(name: String, description: String) = personaContext {
        this.name = name
        this.description = description
        this.weights.add(
            personaWeight {
                this.name = "curiosity"
                this.description = "how curious they are about new features"
                this.weight = 80
            }
        )
        this.weights.add(
            personaWeight {
                this.name = "attention-to-detail"
                this.description = "how detail-oriented they are"
                this.weight = 85
            }
        )
        this.attributes.add(
            attribute {
                this.attribute = "analytical"
                this.weight = 90
            }
        )
        this.attributes.add(
            attribute {
                this.attribute = "collaborative"
                this.weight = 75
            }
        )
    }
}
