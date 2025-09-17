package metisloop.services.account.db

import java.time.OffsetDateTime
import metisloop.services.account.db.enums.UserRole
import metisloop.services.account.db.enums.UserStatus
import metisloop.services.account.db.tables.records.UsersRecord
import metisloop.services.account.db.tables.references.USERS
import metisloop.shared.lib.db.Dao
import org.jooq.DSLContext

class UserDao(dslContext: DSLContext) : Dao(dslContext) {

    fun insert(
        userId: String,
        subId: String,
        role: UserRole,
        status: UserStatus,
        organizationId: String,
    ) = withTransactionReturning {
        it.insertInto(USERS)
            .set(USERS.USER_ID, userId)
            .set(USERS.SUBJECT_ID, subId)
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
        return dslContext.selectFrom(USERS).where(USERS.SUBJECT_ID.eq(subId)).fetchOne()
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

    fun update(userId: String, role: UserRole) = withTransaction {
        it.update(USERS)
            .set(USERS.UPDATED_AT, OffsetDateTime.now())
            .set(USERS.ROLE, role)
            .where(USERS.USER_ID.eq(userId))
            .execute()
    }

    fun delete(userId: String) = withTransaction {
        it.deleteFrom(USERS).where(USERS.USER_ID.eq(userId)).execute()
    }
}
