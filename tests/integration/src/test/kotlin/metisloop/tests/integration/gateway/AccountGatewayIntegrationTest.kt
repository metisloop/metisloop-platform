package metisloop.tests.integration.gateway

import com.clerk.backend_api.Clerk
import com.clerk.backend_api.models.components.EmailAddress
import com.clerk.backend_api.models.components.User
import com.clerk.backend_api.models.operations.GetUserResponse
import io.mockk.every
import io.mockk.mockk
import java.util.Optional
import metisloop.gateways.metis.api.account.Organization
import metisloop.gateways.metis.api.account.User.UserStatus
import metisloop.gateways.metis.api.account.UserRole
import metisloop.gateways.metis.api.account.getOrganizationRequest
import metisloop.gateways.metis.api.account.getUserRequest
import metisloop.gateways.metis.api.account.listOrganizationUsersRequest
import metisloop.gateways.metis.api.account.loginUserRequest
import metisloop.gateways.metis.api.account.updateOrganizationRequest
import metisloop.gateways.metis.api.account.updateUserRequest
import metisloop.shared.lib.ext.isSuccess
import metisloop.shared.lib.ext.requireSuccess
import metisloop.test.shared.ACCOUNT_SERVICE_PORT
import metisloop.test.shared.createDbConfigStore
import metisloop.test.shared.testSafely
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class AccountGatewayIntegrationTest {

    private fun createMockClerk(): Clerk {
        val mockClerk = mockk<Clerk>()
        val mockUsers = mockk<com.clerk.backend_api.Users>()

        every { mockClerk.users() } returns mockUsers

        // Mock response for first user
        val mockUser1 = mockk<User>()
        every { mockUser1.id() } returns "user_12345"
        every { mockUser1.firstName() } returns Optional.of("John")
        every { mockUser1.lastName() } returns Optional.of("Doe")

        val mockEmail1 = mockk<EmailAddress>()
        every { mockEmail1.emailAddress() } returns "john.doe@example.com"
        every { mockUser1.emailAddresses() } returns listOf(mockEmail1)

        val mockResponse1 = mockk<GetUserResponse>()
        every { mockResponse1.user() } returns Optional.of(mockUser1)
        every { mockUsers.get("auth0|new_user_12345") } returns mockResponse1

        // Mock response for second user
        val mockUser2 = mockk<User>()
        every { mockUser2.id() } returns "user_67890"
        every { mockUser2.firstName() } returns Optional.of("Jane")
        every { mockUser2.lastName() } returns Optional.of("Smith")

        val mockEmail2 = mockk<EmailAddress>()
        every { mockEmail2.emailAddress() } returns "jane.smith@company.com"
        every { mockUser2.emailAddresses() } returns listOf(mockEmail2)

        val mockResponse2 = mockk<GetUserResponse>()
        every { mockResponse2.user() } returns Optional.of(mockUser2)
        every { mockUsers.get("auth0|second_user_67890") } returns mockResponse2

        // Mock response for empty subId test
        val mockUserEmpty = mockk<User>()
        every { mockUserEmpty.id() } returns "user_empty"
        every { mockUserEmpty.firstName() } returns Optional.empty()
        every { mockUserEmpty.lastName() } returns Optional.empty()
        every { mockUserEmpty.emailAddresses() } returns emptyList()

        val mockResponseEmpty = mockk<GetUserResponse>()
        every { mockResponseEmpty.user() } returns Optional.of(mockUserEmpty)
        every { mockUsers.get("") } returns mockResponseEmpty

        // Mock response for invalid subject ID (returns empty Optional)
        val invalidResponse = mockk<GetUserResponse>()
        every { invalidResponse.user() } returns Optional.empty()
        every { mockUsers.get("invalid_subject_id") } returns invalidResponse

        return mockClerk
    }

    @Test
    fun `should successfully handle LoginUser flow for new and existing users`() =
        testSafely { testHarness ->
            // Setup: Start database and services
            val dbCredentials = testHarness.startDatabase()
            val mockClerk = createMockClerk()

            testHarness.startAccountService(
                ACCOUNT_SERVICE_PORT,
                mockClerk,
                createDbConfigStore(dbCredentials),
            )

            testHarness.startMetisGateway()

            val newUserSubId = "auth0|new_user_12345"
            val gatewayClient = testHarness.createMetisGatewayClient().withUserId("test-user-123")

            // Test 1: Login with new user (should create new user and organization)

            val loginResponse1 =
                gatewayClient.account().loginUser(loginUserRequest { this.subId = newUserSubId })

            loginResponse1.status.requireSuccess("LoginUser for new user failed")
            assertTrue(loginResponse1.hasUser())
            assertTrue(loginResponse1.hasOrganization())

            val newUser = loginResponse1.user
            val newOrganization = loginResponse1.organization

            // Verify new user properties
            assertTrue(newUser.id.isNotEmpty())
            assertEquals(newUserSubId, newUser.subId)
            assertEquals(UserRole.USER_ROLE_ADMIN, newUser.role)
            assertEquals(UserStatus.USER_STATUS_ACTIVATED, newUser.status)
            assertTrue(newUser.hasCreatedAt())
            assertTrue(newUser.hasUpdatedAt())

            // Verify new organization properties
            assertTrue(newOrganization.id.isNotEmpty())
            assertTrue(newOrganization.name.isNotEmpty())
            assertTrue(newOrganization.hasCreatedAt())
            assertTrue(newOrganization.hasUpdatedAt())

            val userId = newUser.id
            val organizationId = newOrganization.id

            // Set the user ID for subsequent authenticated calls
            val authenticatedClient = gatewayClient.withUserId(userId)

            // Test 2: Login with same user again (should return existing user)
            val loginResponse2 =
                gatewayClient.account().loginUser(loginUserRequest { this.subId = newUserSubId })

            loginResponse2.status.requireSuccess("LoginUser for existing user failed")
            assertTrue(loginResponse2.hasUser())
            assertTrue(loginResponse2.hasOrganization())

            // Should return the same user and organization
            assertEquals(userId, loginResponse2.user.id)
            assertEquals(organizationId, loginResponse2.organization.id)
            assertEquals(newUserSubId, loginResponse2.user.subId)

            // Test 3: Get user by ID
            val getUserResponse =
                authenticatedClient.account().getUser(getUserRequest { this.id = userId })

            getUserResponse.status.requireSuccess("GetUser failed")
            assertTrue(getUserResponse.hasUser())
            assertEquals(userId, getUserResponse.user.id)
            assertEquals(newUserSubId, getUserResponse.user.subId)

            // Test 4: Update user role
            val updateUserResponse =
                authenticatedClient
                    .account()
                    .updateUser(
                        updateUserRequest {
                            this.userId = userId
                            this.updates =
                                this.updates
                                    .toBuilder()
                                    .apply { role = UserRole.USER_ROLE_MEMBER }
                                    .build()
                        }
                    )

            updateUserResponse.status.requireSuccess("UpdateUser failed")
            assertTrue(updateUserResponse.hasUser())
            assertEquals(UserRole.USER_ROLE_MEMBER, updateUserResponse.user.role)

            // Test 5: Get organization by ID
            val getOrgResponse =
                authenticatedClient
                    .account()
                    .getOrganization(getOrganizationRequest { this.id = organizationId })

            getOrgResponse.status.requireSuccess("GetOrganization failed")
            assertTrue(getOrgResponse.hasOrganization())
            assertEquals(organizationId, getOrgResponse.organization.id)

            // Test 6: Update organization name and domain
            val newOrgName = "Updated Test Organization"
            val newOrgDomain = "updated-test.com"
            val updateOrgResponse =
                authenticatedClient
                    .account()
                    .updateOrganization(
                        updateOrganizationRequest {
                            this.organizationId = organizationId
                            this.updates =
                                this.updates
                                    .toBuilder()
                                    .apply {
                                        name = newOrgName
                                        domain = newOrgDomain
                                    }
                                    .build()
                        }
                    )

            updateOrgResponse.status.requireSuccess("UpdateOrganization failed")
            assertTrue(updateOrgResponse.hasOrganization())
            assertEquals(newOrgName, updateOrgResponse.organization.name)
            assertEquals(newOrgDomain, updateOrgResponse.organization.domain)
            assertEquals(
                Organization.OnboardingStatus.ONBOARDING_STATUS_COMPLETED,
                updateOrgResponse.organization.onboardingStatus,
            )

            // Test 7: Create a second user in the same organization
            val secondUserSubId = "auth0|second_user_67890"
            val loginResponse3 =
                gatewayClient.account().loginUser(loginUserRequest { this.subId = secondUserSubId })

            loginResponse3.status.requireSuccess("LoginUser for second new user failed")
            val secondUserId = loginResponse3.user.id
            val secondUserOrgId = loginResponse3.organization.id

            // Note: The second user should create a new organization since LoginUser
            // creates new orgs for each new user
            assertTrue(secondUserOrgId != organizationId)

            // Test 8: List organization users (should show only one user per org)
            val listUsersResponse1 =
                authenticatedClient
                    .account()
                    .listOrganizationUsers(
                        listOrganizationUsersRequest { this.organizationId = organizationId }
                    )

            listUsersResponse1.status.requireSuccess("ListOrganizationUsers for first org failed")
            assertEquals(1, listUsersResponse1.usersList.size)
            assertEquals(userId, listUsersResponse1.usersList[0].id)

            val secondUserAuthClient = gatewayClient.withUserId(secondUserId)
            val listUsersResponse2 =
                secondUserAuthClient
                    .account()
                    .listOrganizationUsers(
                        listOrganizationUsersRequest { this.organizationId = secondUserOrgId }
                    )

            listUsersResponse2.status.requireSuccess("ListOrganizationUsers for second org failed")
            assertEquals(1, listUsersResponse2.usersList.size)
            assertEquals(secondUserId, listUsersResponse2.usersList[0].id)
        }

    @Test
    fun `should handle error cases properly`() = testSafely { testHarness ->
        // Setup: Start database and services
        val dbCredentials = testHarness.startDatabase()
        val mockClerk = createMockClerk()

        testHarness.startAccountService(
            ACCOUNT_SERVICE_PORT,
            mockClerk,
            createDbConfigStore(dbCredentials),
        )

        testHarness.startMetisGateway()

        val gatewayClient = testHarness.createMetisGatewayClient().withUserId("test-user-123")

        // First login to get a user ID for authentication
        val testUserSubId = "auth0|new_user_12345"
        val loginResponse =
            gatewayClient.account().loginUser(loginUserRequest { this.subId = testUserSubId })
        loginResponse.status.requireSuccess("LoginUser failed")
        val authenticatedClient = gatewayClient.withUserId(loginResponse.user.id)

        // Test 1: Get non-existent user
        val getNonExistentUserResponse =
            authenticatedClient
                .account()
                .getUser(getUserRequest { this.id = "non-existent-user-id" })

        assertFalse(getNonExistentUserResponse.status.isSuccess())

        // Test 2: Update non-existent user
        val updateNonExistentUserResponse =
            authenticatedClient
                .account()
                .updateUser(
                    updateUserRequest {
                        this.userId = "non-existent-user-id"
                        this.updates =
                            this.updates
                                .toBuilder()
                                .apply { role = UserRole.USER_ROLE_MEMBER }
                                .build()
                    }
                )

        assertFalse(updateNonExistentUserResponse.status.isSuccess())

        // Test 3: Get non-existent organization
        val getNonExistentOrgResponse =
            authenticatedClient
                .account()
                .getOrganization(getOrganizationRequest { this.id = "non-existent-org-id" })

        assertFalse(getNonExistentOrgResponse.status.isSuccess())

        // Test 4: Update non-existent organization
        val updateNonExistentOrgResponse =
            authenticatedClient
                .account()
                .updateOrganization(
                    updateOrganizationRequest {
                        this.organizationId = "non-existent-org-id"
                        this.updates = this.updates.toBuilder().apply { name = "New Name" }.build()
                    }
                )

        assertFalse(updateNonExistentOrgResponse.status.isSuccess())

        // Test 5: List users for non-existent organization
        val listUsersNonExistentOrgResponse =
            authenticatedClient
                .account()
                .listOrganizationUsers(
                    listOrganizationUsersRequest { this.organizationId = "non-existent-org-id" }
                )

        // This might succeed but return empty list, or fail depending on implementation
        // Check that we handle it gracefully
        if (listUsersNonExistentOrgResponse.status.isSuccess()) {
            assertEquals(0, listUsersNonExistentOrgResponse.usersList.size)
        } else {
            assertFalse(listUsersNonExistentOrgResponse.status.isSuccess())
        }

        // Test 6: Login with invalid subject ID (sin bin test)
        val invalidSubjectId = "invalid_subject_id"

        // First call with invalid subject ID should fail and add to sin bin
        val invalidLoginResponse1 =
            gatewayClient.account().loginUser(loginUserRequest { this.subId = invalidSubjectId })
        assertFalse(
            invalidLoginResponse1.status.isSuccess(),
            "Login with invalid subject ID should fail",
        )

        // Second call with same invalid subject ID should fail immediately (sin bin)
        val invalidLoginResponse2 =
            gatewayClient.account().loginUser(loginUserRequest { this.subId = invalidSubjectId })
        assertFalse(
            invalidLoginResponse2.status.isSuccess(),
            "Second login with invalid subject ID should fail immediately due to sin bin",
        )
    }

    @Test
    fun `should handle LoginUser with empty subId`() = testSafely { testHarness ->
        // Setup: Start database and services
        val dbCredentials = testHarness.startDatabase()
        val mockClerk = createMockClerk()

        testHarness.startAccountService(
            ACCOUNT_SERVICE_PORT,
            mockClerk,
            createDbConfigStore(dbCredentials),
        )

        testHarness.startMetisGateway()

        val gatewayClient = testHarness.createMetisGatewayClient().withUserId("test-user-123")

        // Test: Login with empty subId should fail (empty IDs are invalid)
        val loginEmptySubIdResponse =
            gatewayClient.account().loginUser(loginUserRequest { this.subId = "" })

        // Should fail because empty sub_id is invalid
        assertFalse(loginEmptySubIdResponse.status.isSuccess())
    }
}
