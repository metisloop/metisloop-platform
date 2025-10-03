package metisloop.services.account.db

import java.time.OffsetDateTime
import metisloop.services.account.db.enums.OnboardingStatus
import metisloop.services.account.db.enums.OrganizationStatus
import metisloop.services.account.db.tables.records.AccountOrganizationsRecord
import metisloop.services.account.db.tables.references.ACCOUNT_ORGANIZATIONS
import metisloop.shared.lib.db.Dao
import org.jooq.DSLContext

class OrganizationDao(dslContext: DSLContext) : Dao(dslContext) {

    fun insert(
        organizationId: String,
        name: String,
        domain: String,
        organizationStatus: OrganizationStatus,
        onboardingStatus: OnboardingStatus,
    ) = withTransactionReturning {
        it.insertInto(ACCOUNT_ORGANIZATIONS)
            .set(ACCOUNT_ORGANIZATIONS.ORGANIZATION_ID, organizationId)
            .set(ACCOUNT_ORGANIZATIONS.NAME, name)
            .set(ACCOUNT_ORGANIZATIONS.DOMAIN, domain)
            .set(ACCOUNT_ORGANIZATIONS.ORGANIZATION_STATUS, organizationStatus)
            .set(ACCOUNT_ORGANIZATIONS.ONBOARDING_STATUS, onboardingStatus)
            .execute()

        organizationId
    }

    fun findById(id: Int): AccountOrganizationsRecord? {
        return dslContext
            .selectFrom(ACCOUNT_ORGANIZATIONS)
            .where(ACCOUNT_ORGANIZATIONS.ID.eq(id))
            .fetchOne()
    }

    fun findByOrganizationId(organizationId: String): AccountOrganizationsRecord? {
        return dslContext
            .selectFrom(ACCOUNT_ORGANIZATIONS)
            .where(ACCOUNT_ORGANIZATIONS.ORGANIZATION_ID.eq(organizationId))
            .fetchOne()
    }

    fun findByName(name: String): List<AccountOrganizationsRecord> {
        return dslContext
            .selectFrom(ACCOUNT_ORGANIZATIONS)
            .where(ACCOUNT_ORGANIZATIONS.NAME.eq(name))
            .orderBy(ACCOUNT_ORGANIZATIONS.CREATED_AT.desc())
            .fetch()
    }

    fun findByDomain(domain: String): AccountOrganizationsRecord? {
        return dslContext
            .selectFrom(ACCOUNT_ORGANIZATIONS)
            .where(ACCOUNT_ORGANIZATIONS.DOMAIN.eq(domain))
            .fetchOne()
    }

    fun findAll(): List<AccountOrganizationsRecord> {
        return dslContext
            .selectFrom(ACCOUNT_ORGANIZATIONS)
            .orderBy(ACCOUNT_ORGANIZATIONS.CREATED_AT.desc())
            .fetch()
    }

    fun update(organizationId: String, name: String, domain: String) = withTransaction {
        it.update(ACCOUNT_ORGANIZATIONS)
            .set(ACCOUNT_ORGANIZATIONS.UPDATED_AT, OffsetDateTime.now())
            .set(ACCOUNT_ORGANIZATIONS.NAME, name)
            .set(ACCOUNT_ORGANIZATIONS.DOMAIN, domain)
            .where(ACCOUNT_ORGANIZATIONS.ORGANIZATION_ID.eq(organizationId))
            .execute()
    }

    fun markAsOnboarded(organizationId: String) = withTransaction {
        it.update(ACCOUNT_ORGANIZATIONS)
            .set(ACCOUNT_ORGANIZATIONS.UPDATED_AT, OffsetDateTime.now())
            .set(ACCOUNT_ORGANIZATIONS.ONBOARDING_STATUS, OnboardingStatus.completed)
            .where(ACCOUNT_ORGANIZATIONS.ORGANIZATION_ID.eq(organizationId))
            .execute()
    }

    fun delete(organizationId: String) = withTransaction {
        it.deleteFrom(ACCOUNT_ORGANIZATIONS)
            .where(ACCOUNT_ORGANIZATIONS.ORGANIZATION_ID.eq(organizationId))
            .execute()
    }
}
