package metisloop.tests.integration.gateway

import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import metisloop.gateways.metis.api.interview.SessionEvent
import metisloop.gateways.metis.api.interview.addPersonaRequest
import metisloop.gateways.metis.api.interview.createSessionRequest
import metisloop.gateways.metis.api.interview.personaContext
import metisloop.gateways.metis.api.interview.sendMessageRequest
import metisloop.gateways.metis.api.interview.streamSessionRequest
import metisloop.shared.lib.ext.requireSuccess
import metisloop.shared.lib.patterns.observe
import metisloop.test.shared.FLOW_SERVICE_PORT
import metisloop.test.shared.INTERVIEW_SERVICE_PORT
import metisloop.test.shared.createDbConfigStore
import metisloop.test.shared.testSafely
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class InterviewGatewayIntegrationTest {

    @Test
    fun `should successfully create session, add personas, and send messages`() =
        testSafely { testHarness ->
            // Setup: Start database and services
            val dbCredentials = testHarness.startDatabase()

            testHarness.startFlowService(FLOW_SERVICE_PORT, createDbConfigStore(dbCredentials))

            testHarness.startInterviewService(
                INTERVIEW_SERVICE_PORT,
                createDbConfigStore(dbCredentials),
            )

            testHarness.startMockModelService()

            testHarness.startMetisGateway()

            val gatewayClient = testHarness.createMetisGatewayClient().withUserId("test-user-123")

            // Test 1: Create an interview session
            val orgId = "test-org-456"
            val createResponse =
                gatewayClient.interview().createSession(createSessionRequest { this.orgId = orgId })

            createResponse.status.requireSuccess("Create Session failed")
            assertTrue(createResponse.session.id.isNotEmpty())
            assertEquals(orgId, createResponse.session.orgId)
            assertEquals(1, createResponse.session.interviewersList.size)
            assertEquals("test-user-123", createResponse.session.interviewersList[0].userId)

            val sessionId = createResponse.session.id

            // Test 2: Add first persona
            val addPersona1Response =
                gatewayClient
                    .interview()
                    .addPersona(
                        addPersonaRequest {
                            this.sessionId = sessionId
                            this.personaId = "persona-tech-lead"
                            this.context = personaContext {
                                this.scenarioRunIds.add("scenario-run-1")
                            }
                        }
                    )

            addPersona1Response.status.requireSuccess("Add first persona failed")
            assertEquals(sessionId, addPersona1Response.session.id)

            // Test 3: Add second persona
            val addPersona2Response =
                gatewayClient
                    .interview()
                    .addPersona(
                        addPersonaRequest {
                            this.sessionId = sessionId
                            this.personaId = "persona-product-manager"
                            this.context = personaContext {
                                this.scenarioRunIds.add("scenario-run-2")
                            }
                        }
                    )

            addPersona2Response.status.requireSuccess("Add second persona failed")
            assertEquals(sessionId, addPersona2Response.session.id)

            // Test 4: Send a chat message
            val sendMessageResponse =
                gatewayClient
                    .interview()
                    .sendMessage(
                        sendMessageRequest {
                            this.sessionId = sessionId
                            this.message = "What are your thoughts on the new feature?"
                        }
                    )

            sendMessageResponse.status.requireSuccess("Send message failed")
            assertEquals(sessionId, sendMessageResponse.session.id)

            // Test 5: Stream session and verify all events are received
            val receivedEvents = Collections.synchronizedList(mutableListOf<SessionEvent>())
            val errors = mutableListOf<Throwable>()
            val expectedEventCount =
                5 // 1 InterviewerAdded + 2 PersonaAdded + 1 InterviewerMessage + 1 PersonaMessage
            // (first response)
            val latch = CountDownLatch(1)

            val observer =
                observe<SessionEvent>(
                    onNext = { event ->
                        receivedEvents.add(event)
                        println(
                            "Received event ${receivedEvents.size}: ${event.eventCase} - $event"
                        )
                        // Count down when we've received all expected events
                        if (receivedEvents.size >= expectedEventCount) {
                            latch.countDown()
                        }
                    },
                    onError = { error ->
                        errors.add(error)
                        error.printStackTrace()
                        latch.countDown()
                    },
                    onComplete = {
                        println("Stream completed with ${receivedEvents.size} events")
                        latch.countDown()
                    },
                )

            // Start streaming session
            gatewayClient
                .interviewAsync()
                .streamSession(streamSessionRequest { this.sessionId = sessionId }, observer)

            // Wait for expected events to be received
            assertTrue(
                latch.await(10, TimeUnit.SECONDS),
                "Did not receive $expectedEventCount events within timeout",
            )

            // Cancel the stream explicitly after receiving all events
            observer.cancel("Test completed - received all expected events")

            assertTrue(errors.isEmpty(), "Stream had errors: ${errors.joinToString()}")

            // Verify we received expected events
            println("Total events received: ${receivedEvents.size}")
            assertTrue(
                receivedEvents.size >= 5,
                "Expected at least 5 events (InterviewerAdded + 2 PersonaAdded + InterviewerMessage + PersonaMessage), got ${receivedEvents.size}",
            )

            // Verify InterviewerAdded event
            val interviewerAdded = receivedEvents.find { it.hasInterviewerAdded() }
            assertNotNull(interviewerAdded, "InterviewerAdded event not received")
            assertEquals("test-user-123", interviewerAdded!!.interviewerAdded.userId)
            println("✓ InterviewerAdded event verified")

            // Verify first PersonaAdded (tech-lead)
            val persona1Added =
                receivedEvents
                    .filter { it.hasPersonaAdded() }
                    .find { it.personaAdded.personaId == "persona-tech-lead" }
            assertNotNull(persona1Added, "First persona (tech-lead) added event not received")
            assertEquals(
                1,
                persona1Added!!.personaAdded.context.scenarioRunIdsCount,
                "First persona should have 1 scenario run",
            )
            println("✓ First PersonaAdded event verified")

            // Verify second PersonaAdded (product-manager)
            val persona2Added =
                receivedEvents
                    .filter { it.hasPersonaAdded() }
                    .find { it.personaAdded.personaId == "persona-product-manager" }
            assertNotNull(
                persona2Added,
                "Second persona (product-manager) added event not received",
            )
            assertEquals(
                1,
                persona2Added!!.personaAdded.context.scenarioRunIdsCount,
                "Second persona should have 1 scenario run",
            )
            println("✓ Second PersonaAdded event verified")

            // Verify InterviewerMessage
            val userMessage = receivedEvents.find { it.hasInterviewerMessage() }
            assertNotNull(userMessage, "User message event not received")
            assertEquals(
                "What are your thoughts on the new feature?",
                userMessage!!.interviewerMessage.message,
            )
            assertEquals("test-user-123", userMessage.interviewerMessage.userId)
            assertTrue(userMessage.interviewerMessage.hasSentAt(), "Message should have timestamp")
            println("✓ InterviewerMessage event verified")

            // Log summary
            val eventSummary =
                receivedEvents
                    .groupingBy { it.eventCase }
                    .eachCount()
                    .entries
                    .joinToString { "${it.key}: ${it.value}" }
            println("Event summary: $eventSummary")
        }
}
