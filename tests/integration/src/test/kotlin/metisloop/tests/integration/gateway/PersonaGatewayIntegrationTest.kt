package metisloop.tests.integration.gateway

import metisloop.gateways.metis.api.Trait
import metisloop.gateways.metis.api.createPersonaRequest
import metisloop.gateways.metis.api.deletePersonaRequest
import metisloop.gateways.metis.api.getPersonaRequest
import metisloop.gateways.metis.api.listPersonasRequest
import metisloop.shared.api.ResponseStatus.StatusCode
import metisloop.shared.proto.ext.isSuccess
import metisloop.shared.proto.ext.requireSuccess
import metisloop.test.shared.PERSONA_SERVICE_PORT
import metisloop.test.shared.createDbConfigStore
import metisloop.test.shared.testSafely
import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class PersonaGatewayIntegrationTest {

    @Test
    fun `should successfully create, get, list, and delete persona through gateway`() =
        testSafely { testHarness ->
            // Setup: Start database and services
            val dbCredentials = testHarness.startDatabase()

            testHarness.startPersonaService(
                PERSONA_SERVICE_PORT,
                createDbConfigStore(dbCredentials),
            )

            testHarness.startMetisGateway()

            val gatewayClient = testHarness.createMetisGatewayClient()

            // Test 0: Try to create a persona without traits (should fail validation)
            val createWithoutTraitsResponse =
                gatewayClient.createPersona(
                    createPersonaRequest {
                        this.name = "Invalid User"
                        this.role = "Test Role"
                        this.traits.add(Trait.TRAIT_UNSPECIFIED)
                    }
                )

            // Should fail validation
            assertEquals(
                createWithoutTraitsResponse.status.code,
                StatusCode.STATUS_CODE_INTERNAL_ERROR,
            )

            // Test 1: Create a persona
            val createResponse =
                gatewayClient.createPersona(
                    createPersonaRequest {
                        this.name = "Test User"
                        this.role = "Software Engineer"
                        this.traits.add(Trait.TRAIT_TECH_SAVVY)
                        this.traits.add(Trait.TRAIT_CURIOUS)
                    }
                )

            createResponse.status.requireSuccess("Create Persona failed")
            Assertions.assertTrue(createResponse.persona.id.isNotEmpty())
            assertEquals("Test User", createResponse.persona.name)
            assertEquals("Software Engineer", createResponse.persona.role)
            Assertions.assertTrue(
                createResponse.persona.traitsList.contains(Trait.TRAIT_TECH_SAVVY)
            )
            Assertions.assertTrue(createResponse.persona.traitsList.contains(Trait.TRAIT_CURIOUS))
            assertEquals(2, createResponse.persona.traitsList.size as Any)

            val personaId = createResponse.persona.id

            // Test 2: Create a second persona for list testing
            val createResponse2 =
                gatewayClient.createPersona(
                    createPersonaRequest {
                        this.name = "Test Manager"
                        this.role = "Project Manager"
                        this.traits.add(Trait.TRAIT_NOVICE)
                    }
                )

            createResponse2.status.requireSuccess("Create second Persona failed")
            val personaId2 = createResponse2.persona.id

            // Test 3: Get the first persona by ID
            val getResponse = gatewayClient.getPersona(getPersonaRequest { this.id = personaId })

            getResponse.status.requireSuccess("Get Persona failed")
            assertEquals(personaId, getResponse.persona.id)
            assertEquals("Test User", getResponse.persona.name)
            assertEquals("Software Engineer", getResponse.persona.role)
            Assertions.assertTrue(getResponse.persona.traitsList.contains(Trait.TRAIT_TECH_SAVVY))
            Assertions.assertTrue(getResponse.persona.traitsList.contains(Trait.TRAIT_CURIOUS))
            assertEquals(2, getResponse.persona.traitsList.size as Any)
            Assertions.assertTrue(getResponse.persona.hasCreatedAt())
            Assertions.assertTrue(getResponse.persona.hasUpdatedAt())

            // Test 4: List all personas
            val listResponse = gatewayClient.listPersonas(listPersonasRequest {})

            listResponse.status.requireSuccess("List Personas failed")
            assertEquals(2, listResponse.personasList.size as Any)

            val listedPersonas = listResponse.personasList.sortedBy { it.name }

            // Verify first persona in list
            val firstPersona = listedPersonas.find { it.id == personaId }
            Assertions.assertNotNull(firstPersona as Any)
            assertEquals("Test User", firstPersona.name)
            assertEquals("Software Engineer", firstPersona.role)
            Assertions.assertTrue(firstPersona.traitsList.contains(Trait.TRAIT_TECH_SAVVY))
            Assertions.assertTrue(firstPersona.traitsList.contains(Trait.TRAIT_CURIOUS))
            assertEquals(2, firstPersona.traitsList.size as Any)

            // Verify second persona in list
            val secondPersona = listedPersonas.find { it.id == personaId2 }
            Assertions.assertNotNull(secondPersona as Any)
            assertEquals("Test Manager", secondPersona.name)
            assertEquals("Project Manager", secondPersona.role)
            Assertions.assertTrue(secondPersona.traitsList.contains(Trait.TRAIT_NOVICE))
            assertEquals(1, secondPersona.traitsList.size as Any)

            // Test 5: Delete the first persona
            val deleteResponse =
                gatewayClient.deletePersona(deletePersonaRequest { this.id = personaId })

            deleteResponse.status.requireSuccess("Delete Persona failed")

            // Test 6: Verify the persona was deleted by trying to get it
            val getDeletedResponse =
                gatewayClient.getPersona(getPersonaRequest { this.id = personaId })

            // Should fail since persona no longer exists
            Assertions.assertFalse(getDeletedResponse.status.isSuccess())

            // Test 7: Verify list now only shows one persona
            val listAfterDeleteResponse = gatewayClient.listPersonas(listPersonasRequest {})

            listAfterDeleteResponse.status.requireSuccess("List Personas after delete failed")
            assertEquals(1, listAfterDeleteResponse.personasList.size as Any)
            assertEquals(personaId2, listAfterDeleteResponse.personasList[0].id)
            assertEquals("Test Manager", listAfterDeleteResponse.personasList[0].name)

            // Test 8: Delete the second persona
            val deleteResponse2 =
                gatewayClient.deletePersona(deletePersonaRequest { this.id = personaId2 })

            deleteResponse2.status.requireSuccess("Delete second Persona failed")

            // Test 9: Verify list is now empty
            val finalListResponse = gatewayClient.listPersonas(listPersonasRequest {})

            finalListResponse.status.requireSuccess("Final List Personas failed")
            Assertions.assertTrue(finalListResponse.personasList.isEmpty())
        }
}
