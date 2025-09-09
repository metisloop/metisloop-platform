package metisloop.shared.lib.db

import org.jooq.DSLContext

abstract class Dao(var dslContext: DSLContext) {

    private val originalContext = dslContext

    fun withTransaction(action: (DSLContext) -> Unit) {
        // If we're already inside a transaction (dslContext != originalContext),
        if (dslContext !== originalContext) {
            action(dslContext)
        } else {
            dslContext.transaction { configuration ->
                val transaction = configuration.dsl()
                startTransaction(transaction)
                action(transaction)
                endTransaction()
            }
        }
    }

    fun <T> withTransactionReturning(action: (DSLContext) -> T): T {
        return if (dslContext !== originalContext) {
            action(dslContext)
        } else {
            dslContext.transactionResult { configuration ->
                val transaction = configuration.dsl()
                startTransaction(transaction)
                val result = action(transaction)
                endTransaction()
                result
            }
        }
    }

    fun startTransaction(txContext: DSLContext) {
        this.dslContext = txContext
    }

    fun endTransaction() {
        this.dslContext = originalContext
    }
}
