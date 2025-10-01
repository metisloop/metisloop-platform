package metisloop.tests.integration.gateway

import metisloop.gateways.metis.api.addPersonaRequest
import metisloop.gateways.metis.api.createSessionRequest
import metisloop.gateways.metis.api.personaContext
import metisloop.gateways.metis.api.sendMessageRequest
import metisloop.shared.lib.ext.requireSuccess
import metisloop.test.shared.FLOW_SERVICE_PORT
import metisloop.test.shared.INTERVIEW_SERVICE_PORT
import metisloop.test.shared.createDbConfigStore
import metisloop.test.shared.testSafely
import org.junit.jupiter.api.Assertions.assertEquals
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
        }
}
