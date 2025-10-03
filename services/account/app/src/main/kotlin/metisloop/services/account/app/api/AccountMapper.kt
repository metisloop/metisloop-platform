package metisloop.services.account.app.api

import metisloop.services.account.api.Organization
import metisloop.services.account.api.Organization.OnboardingStatus
import metisloop.services.account.api.Organization.OrganizationStatus
import metisloop.services.account.api.User
import metisloop.services.account.api.User.UserStatus
import metisloop.services.account.api.UserRole
import metisloop.services.account.api.organization
import metisloop.services.account.api.user
import metisloop.services.account.app.AuthUser
import metisloop.services.account.db.enums.OnboardingStatus as DbOnboardingStatus
import metisloop.services.account.db.enums.OrganizationStatus as DbOrganizationStatus
import metisloop.services.account.db.enums.UserRole as DbUserRole
import metisloop.services.account.db.enums.UserStatus as DbUserStatus
import metisloop.services.account.db.tables.records.AccountOrganizationsRecord
import metisloop.services.account.db.tables.records.AccountUsersRecord
import metisloop.shared.lib.ext.asProtoTimestamp

object AccountMapper {

    fun toProtoUser(userRecord: AccountUsersRecord, authUser: AuthUser): User = user {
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

    fun toProtoOrganization(orgRecord: AccountOrganizationsRecord): Organization = organization {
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

    fun fromDbUserStatus(status: DbUserStatus?): UserStatus {
        return when (status) {
            DbUserStatus.invited -> UserStatus.USER_STATUS_INVITED
            DbUserStatus.activated -> UserStatus.USER_STATUS_ACTIVATED
            DbUserStatus.deactivated -> UserStatus.USER_STATUS_DEACTIVATED
            null -> UserStatus.USER_STATUS_ACTIVATED
        }
    }

    fun fromProtoUserStatus(status: UserStatus): DbUserStatus {
        return when (status) {
            UserStatus.USER_STATUS_INVITED -> DbUserStatus.invited
            UserStatus.USER_STATUS_ACTIVATED -> DbUserStatus.activated
            UserStatus.USER_STATUS_DEACTIVATED -> DbUserStatus.deactivated
            else -> DbUserStatus.activated
        }
    }

    fun fromDbOrganizationStatus(status: DbOrganizationStatus?): OrganizationStatus {
        return when (status) {
            DbOrganizationStatus.activated -> OrganizationStatus.ORGANIZATION_STATUS_ACTIVATED
            DbOrganizationStatus.deactivated -> OrganizationStatus.ORGANIZATION_STATUS_DEACTIVATED
            null -> OrganizationStatus.ORGANIZATION_STATUS_ACTIVATED
        }
    }

    fun fromDbOnboardingStatus(status: DbOnboardingStatus?): OnboardingStatus {
        return when (status) {
            DbOnboardingStatus.not_started -> OnboardingStatus.ONBOARDING_STATUS_NOT_STARTED
            DbOnboardingStatus.in_progress -> OnboardingStatus.ONBOARDING_STATUS_IN_PROGRESS
            DbOnboardingStatus.completed -> OnboardingStatus.ONBOARDING_STATUS_COMPLETED
            null -> OnboardingStatus.ONBOARDING_STATUS_NOT_STARTED
        }
    }
}
