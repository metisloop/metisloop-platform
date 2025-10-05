package metisloop.shared.lib.db

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import io.vertx.core.json.JsonObject
import kotlin.math.max
import metisloop.shared.lib.SharedConst
import metisloop.shared.tools.db.JdbcUrlBuilder
import org.jooq.DSLContext
import org.jooq.ExecuteContext
import org.jooq.ExecuteListener
import org.jooq.SQLDialect
import org.jooq.impl.DSL
import org.jooq.impl.DefaultConfiguration
import org.jooq.impl.DefaultExecuteListenerProvider
import org.postgresql.Driver
import org.slf4j.LoggerFactory

abstract class DaoFactory(private val dslContext: DSLContext) {

    fun createTransactionManager(): TransactionManager {
        return TransactionManager(dslContext)
    }

    fun context() = dslContext
}

fun createDslContext(
    config: JsonObject,
    poolSize: Int,
    autoCommit: Boolean = false, // autoCommit is false by default
): DSLContext {
    val dbHost = config.getString(SharedConst.Env.DB_HOST)
    val dbPort = config.getString(SharedConst.Env.DB_PORT)
    val dbName = config.getString(SharedConst.Env.DB_NAME)
    val dbUser = config.getString(SharedConst.Env.DB_USER)
    val dbPassword = config.getString(SharedConst.Env.DB_PASSWORD)

    val jdbcUrl = JdbcUrlBuilder.createJdbcUrl(dbHost, dbPort, dbName)
    return createDslContextWithPool(jdbcUrl, dbUser, dbPassword, poolSize, autoCommit)
}

fun createDslContextWithPool(
    jdbcUrl: String,
    jdbcUser: String,
    jdbcPassword: String,
    poolSize: Int,
    autoCommit: Boolean,
): DSLContext {
    val hikari =
        HikariConfig().apply {
            this.jdbcUrl = jdbcUrl
            this.username = jdbcUser
            this.password = jdbcPassword
            this.driverClassName = Driver::class.java.name
            this.maximumPoolSize = max(5, poolSize)
            this.minimumIdle = minOf(3, poolSize)
            this.initializationFailTimeout = 0
            this.isAutoCommit = autoCommit

            this.connectionTimeout = 30000 // 30 seconds
            this.idleTimeout = 600000 // 10 minutes
            this.maxLifetime = 1800000 // 30 minutes
            this.leakDetectionThreshold = 60000 // Log potential connection leaks
        }
    val dataSource = HikariDataSource(hikari)
    val dslConfig =
        DefaultConfiguration().apply {
            set(dataSource)
            set(SQLDialect.POSTGRES)
            set(DefaultExecuteListenerProvider(QueryExecutionTimeListener()))
        }

    val dslContext = DSL.using(dslConfig)
    try {
        dslContext.fetch("SELECT current_schema()")
        return dslContext
    } catch (e: Exception) {
        dataSource.close() // Clean up pool on failure
        throw RuntimeException("Failed to initialize jOOQ and database connection pool", e)
    }
}

class QueryExecutionTimeListener : ExecuteListener {

    private val logger = LoggerFactory.getLogger(QueryExecutionTimeListener::class.java)
    private val startTime = ThreadLocal<Long>()

    override fun executeStart(ctx: ExecuteContext) {
        startTime.set(System.currentTimeMillis())
    }

    override fun executeEnd(ctx: ExecuteContext) {
        try {
            val start = startTime.get()
            if (start > 0) {
                val executionTime = System.currentTimeMillis() - start
                logger.info("Query executed in $executionTime ms: ${ctx.sql()}")
            } else {
                logger.warn("Query execution time not measured - start time not set: ${ctx.sql()}")
            }
        } catch (e: Exception) {
            logger.error("Failed to log query execution time for query: ${ctx.sql()}", e)
        } finally {
            startTime.remove()
        }
    }
}
