package metisloop.shared.lib.db

import javax.annotation.concurrent.NotThreadSafe
import org.jooq.DSLContext

@NotThreadSafe
class TransactionManager(val dslContext: DSLContext) {

    fun withDaos(vararg daos: Dao, action: () -> Unit) {
        dslContext.transaction { txConfig ->
            val transaction = txConfig.dsl()
            daos.forEach { it.startTransaction(transaction) }
            action()
            daos.forEach { it.endTransaction() }
        }
    }
}
