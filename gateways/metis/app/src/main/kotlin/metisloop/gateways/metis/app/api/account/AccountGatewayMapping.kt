package metisloop.gateways.metis.app.api.account

import metisloop.gateways.metis.api.account.Organization
import metisloop.gateways.metis.api.account.User
import metisloop.gateways.metis.api.account.UserRole
import metisloop.gateways.metis.api.account.organization
import metisloop.gateways.metis.api.account.user
import metisloop.services.account.api.Organization as ServiceOrganization
import metisloop.services.account.api.User as ServiceUser
import metisloop.services.account.api.UserRole as ServiceUserRole

fun asGatewayUser(user: ServiceUser) = user {
    this.id = user.id
    this.subId = user.subId
    this.email = user.email
    this.firstName = user.firstName
    this.lastName = user.lastName
    this.role = asGatewayUserRole(user.role)
    this.status = asGatewayUserStatus(user.status)
    this.createdAt = user.createdAt
    this.updatedAt = user.updatedAt
}

fun asGatewayOrganization(org: ServiceOrganization) = organization {
    this.id = org.id
    this.name = org.name
    this.domain = org.domain
    this.organizationStatus = asGatewayOrganizationStatus(org.organizationStatus)
    this.onboardingStatus = asGatewayOnboardingStatus(org.onboardingStatus)
    this.createdAt = org.createdAt
    this.updatedAt = org.updatedAt
}

fun asGatewayUserRole(role: ServiceUserRole) =
    when (role) {
        ServiceUserRole.USER_ROLE_UNSPECIFIED -> UserRole.USER_ROLE_UNSPECIFIED
        ServiceUserRole.USER_ROLE_ADMIN -> UserRole.USER_ROLE_ADMIN
        ServiceUserRole.USER_ROLE_MEMBER -> UserRole.USER_ROLE_MEMBER
        ServiceUserRole.UNRECOGNIZED -> UserRole.UNRECOGNIZED
    }

fun asServiceUserRole(role: UserRole) =
    when (role) {
        UserRole.USER_ROLE_UNSPECIFIED -> ServiceUserRole.USER_ROLE_UNSPECIFIED
        UserRole.USER_ROLE_ADMIN -> ServiceUserRole.USER_ROLE_ADMIN
        UserRole.USER_ROLE_MEMBER -> ServiceUserRole.USER_ROLE_MEMBER
        UserRole.UNRECOGNIZED -> ServiceUserRole.UNRECOGNIZED
    }

fun asGatewayUserStatus(status: ServiceUser.UserStatus) =
    when (status) {
        ServiceUser.UserStatus.USER_STATUS_UNSPECIFIED -> User.UserStatus.USER_STATUS_UNSPECIFIED
        ServiceUser.UserStatus.USER_STATUS_INVITED -> User.UserStatus.USER_STATUS_INVITED
        ServiceUser.UserStatus.USER_STATUS_ACTIVATED -> User.UserStatus.USER_STATUS_ACTIVATED
        ServiceUser.UserStatus.USER_STATUS_DEACTIVATED -> User.UserStatus.USER_STATUS_DEACTIVATED
        ServiceUser.UserStatus.UNRECOGNIZED -> User.UserStatus.UNRECOGNIZED
    }

fun asGatewayOrganizationStatus(status: ServiceOrganization.OrganizationStatus) =
    when (status) {
        ServiceOrganization.OrganizationStatus.ORGANIZATION_STATUS_UNSPECIFIED ->
            Organization.OrganizationStatus.ORGANIZATION_STATUS_UNSPECIFIED
        ServiceOrganization.OrganizationStatus.ORGANIZATION_STATUS_ACTIVATED ->
            Organization.OrganizationStatus.ORGANIZATION_STATUS_ACTIVATED
        ServiceOrganization.OrganizationStatus.ORGANIZATION_STATUS_DEACTIVATED ->
            Organization.OrganizationStatus.ORGANIZATION_STATUS_DEACTIVATED
        ServiceOrganization.OrganizationStatus.UNRECOGNIZED ->
            Organization.OrganizationStatus.UNRECOGNIZED
    }

fun asGatewayOnboardingStatus(status: ServiceOrganization.OnboardingStatus) =
    when (status) {
        ServiceOrganization.OnboardingStatus.ONBOARDING_STATUS_UNSPECIFIED ->
            Organization.OnboardingStatus.ONBOARDING_STATUS_UNSPECIFIED
        ServiceOrganization.OnboardingStatus.ONBOARDING_STATUS_NOT_STARTED ->
            Organization.OnboardingStatus.ONBOARDING_STATUS_NOT_STARTED
        ServiceOrganization.OnboardingStatus.ONBOARDING_STATUS_IN_PROGRESS ->
            Organization.OnboardingStatus.ONBOARDING_STATUS_IN_PROGRESS
        ServiceOrganization.OnboardingStatus.ONBOARDING_STATUS_COMPLETED ->
            Organization.OnboardingStatus.ONBOARDING_STATUS_COMPLETED
        ServiceOrganization.OnboardingStatus.UNRECOGNIZED ->
            Organization.OnboardingStatus.UNRECOGNIZED
    }
