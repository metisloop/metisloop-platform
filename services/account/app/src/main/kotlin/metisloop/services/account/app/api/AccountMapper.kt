package metisloop.services.account.app.api

import metisloop.services.account.api.Organization
import metisloop.services.account.api.User
import metisloop.services.account.api.UserRole
import metisloop.services.account.api.organization
import metisloop.services.account.api.user
import metisloop.services.account.app.AuthUser
import metisloop.services.account.db.enums.OnboardingStatus as DbOnboardingStatus
import metisloop.services.account.db.enums.OrganizationStatus as DbOrganizationStatus
import metisloop.services.account.db.enums.UserRole as DbUserRole
import metisloop.services.account.db.enums.UserStatus as DbUserStatus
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

    fun fromProtoUserRole(role: UserRole): DbUserRole {
        return when (role) {
            UserRole.USER_ROLE_ADMIN -> DbUserRole.admin
            UserRole.USER_ROLE_MEMBER -> DbUserRole.member
            UserRole.USER_ROLE_UNSPECIFIED -> DbUserRole.member
            UserRole.UNRECOGNIZED -> DbUserRole.member
        }
    }

    fun fromDbUserRole(role: DbUserRole?): UserRole {
        return when (role) {
            DbUserRole.admin -> UserRole.USER_ROLE_ADMIN
            DbUserRole.member -> UserRole.USER_ROLE_MEMBER
            null -> UserRole.USER_ROLE_MEMBER
        }
    }

    fun fromDbUserStatus(status: DbUserStatus?): User.UserStatus {
        return when (status) {
            DbUserStatus.invited -> User.UserStatus.USER_STATUS_INVITED
            DbUserStatus.activated -> User.UserStatus.USER_STATUS_ACTIVATED
            DbUserStatus.deactivated -> User.UserStatus.USER_STATUS_DEACTIVATED
            null -> User.UserStatus.USER_STATUS_ACTIVATED
        }
    }

    fun fromProtoUserStatus(status: User.UserStatus): DbUserStatus {
        return when (status) {
            User.UserStatus.USER_STATUS_INVITED -> DbUserStatus.invited
            User.UserStatus.USER_STATUS_ACTIVATED -> DbUserStatus.activated
            User.UserStatus.USER_STATUS_DEACTIVATED -> DbUserStatus.deactivated
            else -> DbUserStatus.activated
        }
    }

    fun fromDbOrganizationStatus(status: DbOrganizationStatus?): Organization.OrganizationStatus {
        return when (status) {
            DbOrganizationStatus.activated ->
                Organization.OrganizationStatus.ORGANIZATION_STATUS_ACTIVATED
            DbOrganizationStatus.deactivated ->
                Organization.OrganizationStatus.ORGANIZATION_STATUS_DEACTIVATED
            null -> Organization.OrganizationStatus.ORGANIZATION_STATUS_ACTIVATED
        }
    }

    fun fromDbOnboardingStatus(status: DbOnboardingStatus?): Organization.OnboardingStatus {
        return when (status) {
            DbOnboardingStatus.not_started ->
                Organization.OnboardingStatus.ONBOARDING_STATUS_NOT_STARTED
            DbOnboardingStatus.in_progress ->
                Organization.OnboardingStatus.ONBOARDING_STATUS_IN_PROGRESS
            DbOnboardingStatus.completed ->
                Organization.OnboardingStatus.ONBOARDING_STATUS_COMPLETED
            null -> Organization.OnboardingStatus.ONBOARDING_STATUS_NOT_STARTED
        }
    }
}
