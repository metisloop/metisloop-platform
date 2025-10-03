package metisloop.services.account.db

import java.time.OffsetDateTime
import metisloop.services.account.db.enums.UserRole
import metisloop.services.account.db.enums.UserStatus
import metisloop.services.account.db.tables.records.AccountUsersRecord
import metisloop.services.account.db.tables.references.ACCOUNT_USERS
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
        it.insertInto(ACCOUNT_USERS)
            .set(ACCOUNT_USERS.USER_ID, userId)
            .set(ACCOUNT_USERS.SUBJECT_ID, subId)
            .set(ACCOUNT_USERS.ROLE, role)
            .set(ACCOUNT_USERS.STATUS, status)
            .set(ACCOUNT_USERS.ORGANIZATION_ID, organizationId)
            .execute()

        userId
    }

    fun findById(id: Int): AccountUsersRecord? {
        return dslContext.selectFrom(ACCOUNT_USERS).where(ACCOUNT_USERS.ID.eq(id)).fetchOne()
    }

    fun findByUserId(userId: String): AccountUsersRecord? {
        return dslContext
            .selectFrom(ACCOUNT_USERS)
            .where(ACCOUNT_USERS.USER_ID.eq(userId))
            .fetchOne()
    }

    fun findBySubId(subId: String): AccountUsersRecord? {
        return dslContext
            .selectFrom(ACCOUNT_USERS)
            .where(ACCOUNT_USERS.SUBJECT_ID.eq(subId))
            .fetchOne()
    }

    fun findByOrganizationId(organizationId: String): List<AccountUsersRecord> {
        return dslContext
            .selectFrom(ACCOUNT_USERS)
            .where(ACCOUNT_USERS.ORGANIZATION_ID.eq(organizationId))
            .orderBy(ACCOUNT_USERS.CREATED_AT.desc())
            .fetch()
    }

    fun findAll(): List<AccountUsersRecord> {
        return dslContext.selectFrom(ACCOUNT_USERS).orderBy(ACCOUNT_USERS.CREATED_AT.desc()).fetch()
    }

    fun update(userId: String, role: UserRole) = withTransaction {
        it.update(ACCOUNT_USERS)
            .set(ACCOUNT_USERS.UPDATED_AT, OffsetDateTime.now())
            .set(ACCOUNT_USERS.ROLE, role)
            .where(ACCOUNT_USERS.USER_ID.eq(userId))
            .execute()
    }

    fun delete(userId: String) = withTransaction {
        it.deleteFrom(ACCOUNT_USERS).where(ACCOUNT_USERS.USER_ID.eq(userId)).execute()
    }
}
