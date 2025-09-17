package metisloop.services.account.db

import java.time.OffsetDateTime
import metisloop.services.account.db.tables.records.UsersRecord
import metisloop.services.account.db.tables.references.USERS
import metisloop.shared.lib.db.Dao
import org.jooq.DSLContext

class UserDao(dslContext: DSLContext) : Dao(dslContext) {

    fun insert(
        userId: String,
        subId: String,
        email: String?,
        firstName: String?,
        lastName: String?,
        role: String,
        status: String,
        organizationId: String,
    ) = withTransactionReturning {
        it.insertInto(USERS)
            .set(USERS.USER_ID, userId)
            .set(USERS.SUB_ID, subId)
            .set(USERS.EMAIL, email)
            .set(USERS.FIRST_NAME, firstName)
            .set(USERS.LAST_NAME, lastName)
            .set(USERS.ROLE, role)
            .set(USERS.STATUS, status)
            .set(USERS.ORGANIZATION_ID, organizationId)
            .execute()

        userId
    }

    fun findById(id: Int): UsersRecord? {
        return dslContext.selectFrom(USERS).where(USERS.ID.eq(id)).fetchOne()
    }

    fun findByUserId(userId: String): UsersRecord? {
        return dslContext.selectFrom(USERS).where(USERS.USER_ID.eq(userId)).fetchOne()
    }

    fun findBySubId(subId: String): UsersRecord? {
        return dslContext.selectFrom(USERS).where(USERS.SUB_ID.eq(subId)).fetchOne()
    }

    fun findByEmail(email: String): UsersRecord? {
        return dslContext.selectFrom(USERS).where(USERS.EMAIL.eq(email)).fetchOne()
    }

    fun findByOrganizationId(organizationId: String): List<UsersRecord> {
        return dslContext
            .selectFrom(USERS)
            .where(USERS.ORGANIZATION_ID.eq(organizationId))
            .orderBy(USERS.CREATED_AT.desc())
            .fetch()
    }

    fun findAll(): List<UsersRecord> {
        return dslContext.selectFrom(USERS).orderBy(USERS.CREATED_AT.desc()).fetch()
    }

    fun update(
        userId: String,
        email: String? = null,
        firstName: String? = null,
        lastName: String? = null,
        role: String? = null,
        status: String? = null,
    ) = withTransaction {
        val query = it.update(USERS).set(USERS.UPDATED_AT, OffsetDateTime.now())

        email?.let { e -> query.set(USERS.EMAIL, e) }
        firstName?.let { fn -> query.set(USERS.FIRST_NAME, fn) }
        lastName?.let { ln -> query.set(USERS.LAST_NAME, ln) }
        role?.let { r -> query.set(USERS.ROLE, r) }
        status?.let { s -> query.set(USERS.STATUS, s) }

        query.where(USERS.USER_ID.eq(userId)).execute()
    }

    fun delete(userId: String) = withTransaction {
        it.deleteFrom(USERS).where(USERS.USER_ID.eq(userId)).execute()
    }
}
