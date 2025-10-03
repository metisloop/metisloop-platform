package metisloop.tests.integration.gateway

import com.clerk.backend_api.Clerk
import com.clerk.backend_api.models.components.EmailAddress
import com.clerk.backend_api.models.components.User
import com.clerk.backend_api.models.operations.GetUserResponse
import io.mockk.every
import io.mockk.mockk
import java.util.Optional
import metisloop.gateways.metis.api.persona.PersonaStatus
import metisloop.gateways.metis.api.persona.attribute
import metisloop.gateways.metis.api.persona.createPersonaRequest
import metisloop.gateways.metis.api.persona.generateAttributesRequest
import metisloop.gateways.metis.api.persona.generateSummaryRequest
import metisloop.gateways.metis.api.persona.generateWeightsRequest
import metisloop.gateways.metis.api.persona.getPersonaRequest
import metisloop.gateways.metis.api.persona.listPersonasRequest
import metisloop.gateways.metis.api.persona.personaWeight
import metisloop.gateways.metis.api.persona.updatePersonaRequest
import metisloop.services.model.api.SubmitGenerationResponseKt.chatResponse
import metisloop.shared.lib.ext.requireSuccess
import metisloop.shared.lib.ext.toJsonStruct
import metisloop.test.shared.PERSONA_SERVICE_PORT
import metisloop.test.shared.createDbConfigStore
import metisloop.test.shared.testSafely
import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class PersonaGatewayIntegrationTest {

    data class AttributesList(val attributes: List<AttributeData>)

    data class AttributeData(val attribute: String, val weight: Int)

    data class WeightsList(val weights: List<WeightData>)

    data class WeightData(val name: String, val description: String, val weight: Int)

    data class PersonaSummary(val summary: String)

    private fun createMockClerk(): Clerk {
        val mockClerk = mockk<Clerk>()
        val mockUsers = mockk<com.clerk.backend_api.Users>()

        every { mockClerk.users() } returns mockUsers

        val mockUser = mockk<User>()
        every { mockUser.id() } returns "user_test"
        every { mockUser.firstName() } returns Optional.of("Test")
        every { mockUser.lastName() } returns Optional.of("User")

        val mockEmail = mockk<EmailAddress>()
        every { mockEmail.emailAddress() } returns "test@example.com"
        every { mockUser.emailAddresses() } returns listOf(mockEmail)

        val mockResponse = mockk<GetUserResponse>()
        every { mockResponse.user() } returns Optional.of(mockUser)
        every { mockUsers.get("auth0|test_user_login") } returns mockResponse

        return mockClerk
    }

    @Test
    fun `should successfully create, get, list, and update persona through gateway`() =
        testSafely { testHarness ->
            // Setup: Start database and services
            val dbCredentials = testHarness.startDatabase()

            // Start mock model service for summary generation BEFORE persona service
            val mockSummary =
                PersonaSummary(
                    summary =
                        "This is a software engineer persona with 75/100 experience level. " +
                            "They are highly tech-savvy (85/100) and extremely curious (90/100), " +
                            "always seeking to learn new technologies and solve complex problems."
                )
            testHarness.startMockModelService(
                chatGenerator = { chatResponse { this.jsonResponse = mockSummary.toJsonStruct() } }
            )

            testHarness.startPersonaService(
                PERSONA_SERVICE_PORT,
                createDbConfigStore(dbCredentials),
            )

            testHarness.startMetisGateway()

            val gatewayClient =
                testHarness
                    .createMetisGatewayClient()
                    .withUserId("d318f93a-df5b-43e9-9b06-df7fb21a76b7")

            // Test 1: Generate summary for persona
            val orgId = "orgId"
            val weights =
                listOf(
                    personaWeight {
                        this.name = "experience"
                        this.description = "Level of experience"
                        this.weight = 75
                    }
                )
            val attributes =
                listOf(
                    attribute {
                        this.attribute = "tech_savvy"
                        this.weight = 85
                    },
                    attribute {
                        this.attribute = "curious"
                        this.weight = 90
                    },
                )

            val summaryResponse =
                gatewayClient
                    .persona()
                    .generateSummary(
                        generateSummaryRequest {
                            this.name = "Test User"
                            this.description = "Software Engineer persona"
                            this.weights.addAll(weights)
                            this.attributes.addAll(attributes)
                        }
                    )

            summaryResponse.status.requireSuccess("Generate Summary failed")
            Assertions.assertTrue(summaryResponse.hasSummary())
            Assertions.assertTrue(summaryResponse.summary.isNotBlank())
            assertEquals(mockSummary.summary, summaryResponse.summary)

            // Test 2: Create a persona with the generated summary
            val createResponse =
                gatewayClient
                    .persona()
                    .createPersona(
                        createPersonaRequest {
                            this.orgId = orgId
                            this.name = "Test User"
                            this.description = "Software Engineer persona"
                            this.weights.addAll(weights)
                            this.attributes.addAll(attributes)
                            this.generatedSummary = summaryResponse.summary
                        }
                    )

            createResponse.status.requireSuccess("Create Persona failed")
            Assertions.assertTrue(createResponse.persona.id.isNotEmpty())
            assertEquals("Test User", createResponse.persona.name)
            assertEquals("Software Engineer persona", createResponse.persona.description)
            assertEquals(1, createResponse.persona.weightsList.size)
            assertEquals("experience", createResponse.persona.weightsList[0].name)
            assertEquals(2, createResponse.persona.attributesList.size)
            assertEquals(summaryResponse.summary, createResponse.persona.generatedSummary)

            val personaId = createResponse.persona.id

            // Test 3: Create a second persona for list testing
            val createResponse2 =
                gatewayClient
                    .persona()
                    .createPersona(
                        createPersonaRequest {
                            this.orgId = orgId
                            this.name = "Test Manager"
                            this.description = "Project Manager persona"
                            this.attributes.add(
                                attribute {
                                    this.attribute = "novice"
                                    this.weight = 30
                                }
                            )
                            this.generatedSummary =
                                "A project manager persona with low technical skills (novice: 30/100)."
                        }
                    )

            createResponse2.status.requireSuccess("Create second Persona failed")
            val personaId2 = createResponse2.persona.id

            // Test 4: Get the first persona by ID
            val getResponse =
                gatewayClient.persona().getPersona(getPersonaRequest { this.id = personaId })

            getResponse.status.requireSuccess("Get Persona failed")
            assertEquals(personaId, getResponse.persona.id)
            assertEquals("Test User", getResponse.persona.name)
            assertEquals("Software Engineer persona", getResponse.persona.description)
            assertEquals(1, getResponse.persona.weightsList.size)
            assertEquals(2, getResponse.persona.attributesList.size)
            Assertions.assertTrue(getResponse.persona.hasCreatedAt())
            Assertions.assertTrue(getResponse.persona.hasUpdatedAt())

            // Test 5: List all personas
            val listResponse =
                gatewayClient.persona().listPersonas(listPersonasRequest { this.orgId = orgId })

            listResponse.status.requireSuccess("List Personas failed")
            assertEquals(2, listResponse.personasList.size as Any)

            val listedPersonas = listResponse.personasList.sortedBy { it.name }

            // Verify first persona in list
            val firstPersona = listedPersonas.find { it.id == personaId }
            Assertions.assertNotNull(firstPersona as Any)
            assertEquals("Test User", firstPersona.name)
            assertEquals("Software Engineer persona", firstPersona.description)
            assertEquals(1, firstPersona.weightsList.size)
            assertEquals(2, firstPersona.attributesList.size)

            // Verify second persona in list
            val secondPersona = listedPersonas.find { it.id == personaId2 }
            Assertions.assertNotNull(secondPersona as Any)
            assertEquals("Test Manager", secondPersona.name)
            assertEquals("Project Manager persona", secondPersona.description)
            assertEquals(0, secondPersona.weightsList.size)
            assertEquals(1, secondPersona.attributesList.size)

            // Test 6: Update the first persona's status to DEACTIVATED
            val updateResponse =
                gatewayClient.updatePersona(
                    updatePersonaRequest {
                        this.id = personaId
                        this.updates =
                            metisloop.gateways.metis.api.persona.UpdatePersonaRequest.PersonaUpdates
                                .newBuilder()
                                .setStatus(PersonaStatus.PERSONA_STATUS_DEACTIVATED)
                                .build()
                    }
                )

            updateResponse.status.requireSuccess("Update Persona status failed")

            // Test 7: Verify the persona status was updated
            val getUpdatedResponse =
                gatewayClient.persona().getPersona(getPersonaRequest { this.id = personaId })

            getUpdatedResponse.status.requireSuccess("Get updated Persona failed")
            assertEquals(
                PersonaStatus.PERSONA_STATUS_DEACTIVATED,
                getUpdatedResponse.persona.status,
            )
            assertEquals("Test User", getUpdatedResponse.persona.name) // Name should be unchanged

            // Test 8: Update the persona's name
            val updateNameResponse =
                gatewayClient.updatePersona(
                    updatePersonaRequest {
                        this.id = personaId
                        this.updates =
                            metisloop.gateways.metis.api.persona.UpdatePersonaRequest.PersonaUpdates
                                .newBuilder()
                                .setName("Updated Test User")
                                .build()
                    }
                )

            updateNameResponse.status.requireSuccess("Update Persona name failed")

            // Test 9: Verify the persona name was updated
            val getUpdatedNameResponse =
                gatewayClient.persona().getPersona(getPersonaRequest { this.id = personaId })

            getUpdatedNameResponse.status.requireSuccess("Get persona with updated name failed")
            assertEquals("Updated Test User", getUpdatedNameResponse.persona.name)
            assertEquals(
                PersonaStatus.PERSONA_STATUS_DEACTIVATED,
                getUpdatedNameResponse.persona.status,
            ) // Status should be unchanged

            // Test 10: Update both name and status together
            val updateBothResponse =
                gatewayClient.updatePersona(
                    updatePersonaRequest {
                        this.id = personaId2
                        this.updates =
                            metisloop.gateways.metis.api.persona.UpdatePersonaRequest.PersonaUpdates
                                .newBuilder()
                                .setName("Updated Manager")
                                .setStatus(PersonaStatus.PERSONA_STATUS_ACTIVATED)
                                .build()
                    }
                )

            updateBothResponse.status.requireSuccess("Update Persona name and status failed")

            // Test 11: Verify both fields were updated
            val getBothUpdatedResponse =
                gatewayClient.persona().getPersona(getPersonaRequest { this.id = personaId2 })

            getBothUpdatedResponse.status.requireSuccess("Get persona with both updates failed")
            assertEquals("Updated Manager", getBothUpdatedResponse.persona.name)
            assertEquals(
                PersonaStatus.PERSONA_STATUS_ACTIVATED,
                getBothUpdatedResponse.persona.status,
            )
        }

    @Test
    fun `should reject requests without authentication header`() = testSafely { testHarness ->
        // Setup: Start database and services
        val dbCredentials = testHarness.startDatabase()

        testHarness.startPersonaService(PERSONA_SERVICE_PORT, createDbConfigStore(dbCredentials))

        testHarness.startMetisGateway()

        // Create client WITHOUT setting user ID - this should fail authentication
        val unauthenticatedClient = testHarness.createMetisGatewayClient()

        // Test: Try to list personas without authentication header
        try {
            unauthenticatedClient.persona().listPersonas(listPersonasRequest {})
            Assertions.fail<String>("Expected authentication to fail, but request succeeded")
        } catch (e: Exception) {
            // Expected - should get UNAUTHENTICATED status
            Assertions.assertTrue(
                e.message?.contains("UNAUTHENTICATED") == true,
                "Expected UNAUTHENTICATED error, got: ${e.message}",
            )
        }

        // Test: Try to create persona without authentication header
        try {
            unauthenticatedClient
                .persona()
                .createPersona(
                    createPersonaRequest {
                        this.name = "Test User"
                        this.description = "Software Engineer"
                        this.attributes.add(
                            attribute {
                                this.attribute = "tech_savvy"
                                this.weight = 85
                            }
                        )
                        this.generatedSummary = "A software engineer persona"
                    }
                )
            Assertions.fail<String>("Expected authentication to fail, but request succeeded")
        } catch (e: Exception) {
            // Expected - should get UNAUTHENTICATED status
            Assertions.assertTrue(
                e.message?.contains("UNAUTHENTICATED") == true,
                "Expected UNAUTHENTICATED error, got: ${e.message}",
            )
        }
    }

    @Test
    fun `should allow LoginUser without authentication header`() = testSafely { testHarness ->
        // Setup: Start database and services
        val dbCredentials = testHarness.startDatabase()
        val mockClerk = createMockClerk()

        testHarness.startAccountService(
            metisloop.test.shared.ACCOUNT_SERVICE_PORT,
            mockClerk,
            createDbConfigStore(dbCredentials),
        )

        testHarness.startMetisGateway()

        // Create client WITHOUT setting user ID - LoginUser should still work
        val unauthenticatedClient = testHarness.createMetisGatewayClient()

        // Test: LoginUser should work without authentication header
        val loginResponse =
            unauthenticatedClient
                .account()
                .loginUser(
                    metisloop.gateways.metis.api.account.loginUserRequest {
                        this.subId = "auth0|test_user_login"
                    }
                )

        // Should succeed
        loginResponse.status.requireSuccess("LoginUser should work without authentication")
        Assertions.assertTrue(loginResponse.hasUser())
        Assertions.assertTrue(loginResponse.hasOrganization())
    }

    @Test
    fun `should successfully generate persona attributes`() = testSafely { testHarness ->
        // Setup: Start database and services
        val dbCredentials = testHarness.startDatabase()
        val mockClerk = createMockClerk()

        testHarness.startAccountService(
            metisloop.test.shared.ACCOUNT_SERVICE_PORT,
            mockClerk,
            createDbConfigStore(dbCredentials),
        )

        testHarness.startPersonaService(PERSONA_SERVICE_PORT, createDbConfigStore(dbCredentials))

        val mockAttributes =
            AttributesList(
                attributes =
                    listOf(
                        AttributeData("easily_confused", 85),
                        AttributeData("requires_clear_navigation", 75),
                        AttributeData("low_tech_comfort", 70),
                        AttributeData("patient_when_stuck", 60),
                        AttributeData("prefers_simple_interfaces", 80),
                    )
            )

        testHarness.startMockModelService(
            chatGenerator = { chatResponse { this.jsonResponse = mockAttributes.toJsonStruct() } }
        )
        testHarness.startMetisGateway()

        val gatewayClient =
            testHarness
                .createMetisGatewayClient()
                .withUserId("d318f93a-df5b-43e9-9b06-df7fb21a76b7")

        // Test: Generate persona attributes
        val generateResponse =
            gatewayClient
                .persona()
                .generateAttributes(
                    generateAttributesRequest {
                        this.name = "Confused User"
                        this.description =
                            "A user who easily gets overwhelmed by complex interfaces and needs obvious navigation cues"
                        this.weights.add(
                            personaWeight {
                                this.name = "confusion_level"
                                this.description = "How easily the user gets confused"
                                this.weight = 85
                            }
                        )
                        this.weights.add(
                            personaWeight {
                                this.name = "patience"
                                this.description = "User's patience level"
                                this.weight = 60
                            }
                        )
                    }
                )

        // Verify response
        generateResponse.status.requireSuccess("Generate Attributes failed")
        Assertions.assertTrue(generateResponse.attributesList.isNotEmpty())

        // Should return 5-8 attributes
        Assertions.assertTrue(
            generateResponse.attributesList.size in 5..8,
            "Expected 5-8 attributes, got ${generateResponse.attributesList.size}",
        )

        // Verify each attribute has valid weight and descriptive name
        generateResponse.attributesList.forEach { attr ->
            Assertions.assertTrue(
                attr.weight in 0..100,
                "Attribute weight should be 0-100, got ${attr.weight}",
            )
            Assertions.assertTrue(attr.attribute.isNotBlank(), "Attribute name should not be blank")
            Assertions.assertTrue(
                attr.attribute.contains("_") || attr.attribute.all { it.isLowerCase() },
                "Attribute name should be snake_case or lowercase: ${attr.attribute}",
            )
        }

        // Log generated attributes for verification
        println("Generated attributes for 'Confused User':")
        generateResponse.attributesList.forEach { attr ->
            println("  - ${attr.attribute}: ${attr.weight}")
        }
    }

    @Test
    fun `should successfully generate persona weights`() = testSafely { testHarness ->
        // Setup: Start database and services
        val dbCredentials = testHarness.startDatabase()
        val mockClerk = createMockClerk()

        testHarness.startAccountService(
            metisloop.test.shared.ACCOUNT_SERVICE_PORT,
            mockClerk,
            createDbConfigStore(dbCredentials),
        )

        testHarness.startPersonaService(PERSONA_SERVICE_PORT, createDbConfigStore(dbCredentials))

        val mockWeights =
            WeightsList(
                weights =
                    listOf(
                        WeightData(
                            "confidence",
                            "High confidence leads to quick, decisive navigation",
                            85,
                        ),
                        WeightData(
                            "distraction",
                            "Low distraction means focused browsing patterns",
                            20,
                        ),
                        WeightData(
                            "patience",
                            "Moderate patience with slow-loading interfaces",
                            65,
                        ),
                        WeightData(
                            "technical_comfort",
                            "High comfort with complex technical interfaces",
                            90,
                        ),
                    )
            )

        testHarness.startMockModelService(
            chatGenerator = { chatResponse { this.jsonResponse = mockWeights.toJsonStruct() } }
        )
        testHarness.startMetisGateway()

        val gatewayClient =
            testHarness
                .createMetisGatewayClient()
                .withUserId("d318f93a-df5b-43e9-9b06-df7fb21a76b7")

        // Test: Generate persona weights
        val generateResponse =
            gatewayClient
                .persona()
                .generateWeights(
                    generateWeightsRequest {
                        this.name = "Senior Developer"
                        this.description =
                            "An experienced software developer with high technical skills and confidence"
                        this.weightDetails.add(
                            metisloop.gateways.metis.api.persona.GenerateWeightsRequest.WeightDetail
                                .newBuilder()
                                .setName("confidence")
                                .setDescription("Level of confidence when navigating interfaces")
                                .build()
                        )
                        this.weightDetails.add(
                            metisloop.gateways.metis.api.persona.GenerateWeightsRequest.WeightDetail
                                .newBuilder()
                                .setName("distraction")
                                .setDescription("How easily distracted while browsing")
                                .build()
                        )
                        this.weightDetails.add(
                            metisloop.gateways.metis.api.persona.GenerateWeightsRequest.WeightDetail
                                .newBuilder()
                                .setName("patience")
                                .setDescription("Tolerance for slow loading or errors")
                                .build()
                        )
                        this.weightDetails.add(
                            metisloop.gateways.metis.api.persona.GenerateWeightsRequest.WeightDetail
                                .newBuilder()
                                .setName("technical_comfort")
                                .setDescription("Comfort level with technical interfaces")
                                .build()
                        )
                    }
                )

        // Verify response
        generateResponse.status.requireSuccess("Generate Weights failed")
        Assertions.assertTrue(generateResponse.weightsList.isNotEmpty())

        // Should return the requested number of weights
        assertEquals(4, generateResponse.weightsList.size)

        // Verify each weight has valid properties
        generateResponse.weightsList.forEach { weight ->
            Assertions.assertTrue(
                weight.weight in 0..100,
                "Weight value should be 0-100, got ${weight.weight}",
            )
            Assertions.assertTrue(weight.name.isNotBlank(), "Weight name should not be blank")
            Assertions.assertTrue(
                weight.description.isNotBlank(),
                "Weight description should not be blank",
            )
        }

        // Verify all requested weight names are present
        val returnedNames = generateResponse.weightsList.map { it.name }.toSet()
        val expectedNames = setOf("confidence", "distraction", "patience", "technical_comfort")
        assertEquals(expectedNames, returnedNames, "All requested weight names should be returned")

        // Log generated weights for verification
        println("Generated weights for 'Senior Developer':")
        generateResponse.weightsList.forEach { weight ->
            println("  - ${weight.name}: ${weight.weight} (${weight.description})")
        }
    }
}
