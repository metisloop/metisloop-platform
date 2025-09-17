package metisloop.services.account.db

import metisloop.shared.lib.db.TransactionManager
import org.jooq.DSLContext

class AccountDaoFactory(private val dslContext: DSLContext) {

    fun createUserDao(): UserDao = UserDao(dslContext)

    fun createOrganizationDao(): OrganizationDao = OrganizationDao(dslContext)

    fun createTransactionManager(): TransactionManager = TransactionManager(dslContext)
}
