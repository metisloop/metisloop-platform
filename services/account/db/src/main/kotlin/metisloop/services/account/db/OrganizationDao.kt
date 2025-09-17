package metisloop.services.account.db

import java.time.OffsetDateTime
import metisloop.services.account.db.tables.records.OrganizationsRecord
import metisloop.services.account.db.tables.references.ORGANIZATIONS
import metisloop.shared.lib.db.Dao
import org.jooq.DSLContext

class OrganizationDao(dslContext: DSLContext) : Dao(dslContext) {

    fun insert(
        organizationId: String,
        name: String,
        domain: String?,
        organizationStatus: String,
        onboardingStatus: String,
    ) = withTransactionReturning {
        it.insertInto(ORGANIZATIONS)
            .set(ORGANIZATIONS.ORGANIZATION_ID, organizationId)
            .set(ORGANIZATIONS.NAME, name)
            .set(ORGANIZATIONS.DOMAIN, domain)
            .set(ORGANIZATIONS.ORGANIZATION_STATUS, organizationStatus)
            .set(ORGANIZATIONS.ONBOARDING_STATUS, onboardingStatus)
            .execute()

        organizationId
    }

    fun findById(id: Int): OrganizationsRecord? {
        return dslContext.selectFrom(ORGANIZATIONS).where(ORGANIZATIONS.ID.eq(id)).fetchOne()
    }

    fun findByOrganizationId(organizationId: String): OrganizationsRecord? {
        return dslContext
            .selectFrom(ORGANIZATIONS)
            .where(ORGANIZATIONS.ORGANIZATION_ID.eq(organizationId))
            .fetchOne()
    }

    fun findByName(name: String): List<OrganizationsRecord> {
        return dslContext
            .selectFrom(ORGANIZATIONS)
            .where(ORGANIZATIONS.NAME.eq(name))
            .orderBy(ORGANIZATIONS.CREATED_AT.desc())
            .fetch()
    }

    fun findByDomain(domain: String): OrganizationsRecord? {
        return dslContext
            .selectFrom(ORGANIZATIONS)
            .where(ORGANIZATIONS.DOMAIN.eq(domain))
            .fetchOne()
    }

    fun findAll(): List<OrganizationsRecord> {
        return dslContext.selectFrom(ORGANIZATIONS).orderBy(ORGANIZATIONS.CREATED_AT.desc()).fetch()
    }

    fun update(
        organizationId: String,
        name: String? = null,
        domain: String? = null,
        organizationStatus: String? = null,
        onboardingStatus: String? = null,
    ) = withTransaction {
        val query = it.update(ORGANIZATIONS).set(ORGANIZATIONS.UPDATED_AT, OffsetDateTime.now())

        name?.let { n -> query.set(ORGANIZATIONS.NAME, n) }
        domain?.let { d -> query.set(ORGANIZATIONS.DOMAIN, d) }
        organizationStatus?.let { os -> query.set(ORGANIZATIONS.ORGANIZATION_STATUS, os) }
        onboardingStatus?.let { ons -> query.set(ORGANIZATIONS.ONBOARDING_STATUS, ons) }

        query.where(ORGANIZATIONS.ORGANIZATION_ID.eq(organizationId)).execute()
    }

    fun delete(organizationId: String) = withTransaction {
        it.deleteFrom(ORGANIZATIONS)
            .where(ORGANIZATIONS.ORGANIZATION_ID.eq(organizationId))
            .execute()
    }
}
