package metisloop.services.account.app.api

import metisloop.services.account.api.Organization
import metisloop.services.account.api.User
import metisloop.services.account.api.UserRole
import metisloop.services.account.api.organization
import metisloop.services.account.api.user
import metisloop.services.account.app.AuthUser
import metisloop.services.account.db.tables.records.OrganizationsRecord
import metisloop.services.account.db.tables.records.UsersRecord
import metisloop.shared.lib.ext.asProtoTimestamp

object AccountMapper {

    fun toProtoUser(userRecord: UsersRecord, authUser: AuthUser): User = user {
        id = userRecord.userId!!
        subId = userRecord.subjectId!!
        email = authUser.emailAddress
        firstName = authUser.firstName
        lastName = authUser.lastName
        role = fromDbUserRole(userRecord.role!!)
        status = fromDbUserStatus(userRecord.status!!)
        createdAt = userRecord.createdAt!!.asProtoTimestamp()
        updatedAt = userRecord.updatedAt!!.asProtoTimestamp()
    }

    fun toProtoOrganization(orgRecord: OrganizationsRecord): Organization = organization {
        id = orgRecord.organizationId!!
        name = orgRecord.name!!
        domain = orgRecord.domain ?: ""
        organizationStatus = fromDbOrganizationStatus(orgRecord.organizationStatus!!)
        onboardingStatus = fromDbOnboardingStatus(orgRecord.onboardingStatus!!)
        createdAt = orgRecord.createdAt!!.asProtoTimestamp()
        updatedAt = orgRecord.updatedAt!!.asProtoTimestamp()
    }

    fun fromProtoUserRole(role: UserRole): String {
        return when (role) {
            UserRole.USER_ROLE_ADMIN -> "USER_ROLE_ADMIN"
            UserRole.USER_ROLE_MEMBER -> "USER_ROLE_MEMBER"
            UserRole.USER_ROLE_UNSPECIFIED -> "USER_ROLE_MEMBER"
            UserRole.UNRECOGNIZED -> "USER_ROLE_MEMBER"
        }
    }

    fun fromDbUserRole(role: String): UserRole {
        return when (role) {
            "USER_ROLE_ADMIN" -> UserRole.USER_ROLE_ADMIN
            "USER_ROLE_MEMBER" -> UserRole.USER_ROLE_MEMBER
            else -> UserRole.USER_ROLE_MEMBER
        }
    }

    fun fromDbUserStatus(status: String): User.UserStatus {
        return when (status) {
            "USER_STATUS_ADMIN" -> User.UserStatus.USER_STATUS_ADMIN
            "USER_STATUS_MEMBER" -> User.UserStatus.USER_STATUS_MEMBER
            else -> User.UserStatus.USER_STATUS_MEMBER
        }
    }

    fun fromDbOrganizationStatus(status: String): Organization.OrganizationStatus {
        return when (status) {
            "ORGANIZATION_STATUS_ACTIVATED" ->
                Organization.OrganizationStatus.ORGANIZATION_STATUS_ACTIVATED
            "ORGANIZATION_STATUS_DEACTIVATED" ->
                Organization.OrganizationStatus.ORGANIZATION_STATUS_DEACTIVATED
            else -> Organization.OrganizationStatus.ORGANIZATION_STATUS_ACTIVATED
        }
    }

    fun fromDbOnboardingStatus(status: String): Organization.OnboardingStatus {
        return when (status) {
            "ONBOARDING_STATUS_NOT_STARTED" ->
                Organization.OnboardingStatus.ONBOARDING_STATUS_NOT_STARTED
            "ONBOARDING_STATUS_IN_PROGRESS" ->
                Organization.OnboardingStatus.ONBOARDING_STATUS_IN_PROGRESS
            "ONBOARDING_STATUS_COMPLETED" ->
                Organization.OnboardingStatus.ONBOARDING_STATUS_COMPLETED
            else -> Organization.OnboardingStatus.ONBOARDING_STATUS_NOT_STARTED
        }
    }
}
