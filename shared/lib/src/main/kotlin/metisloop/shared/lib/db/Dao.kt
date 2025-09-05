package metisloop.shared.lib.db

import org.jooq.DSLContext

abstract class Dao(var dslContext: DSLContext) {

    private val originalContext = dslContext

    fun withTransaction(action: (DSLContext) -> Unit) {
        dslContext.transaction { configuration ->
            val transaction = configuration.dsl()
            startTransaction(transaction)
            action(transaction)
            endTransaction()
        }
    }

    fun startTransaction(txContext: DSLContext) {
        this.dslContext = txContext
    }

    fun endTransaction() {
        this.dslContext = originalContext
    }
}
