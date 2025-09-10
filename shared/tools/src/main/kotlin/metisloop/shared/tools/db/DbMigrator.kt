package metisloop.shared.tools.db

import io.vertx.core.json.JsonObject
import org.flywaydb.core.Flyway
import org.slf4j.LoggerFactory

class DbMigrator(
    val jdbcUrl: String,
    val jdbcUser: String,
    val jdbcPassword: String,
    val schema: String,
) {
    private val logger = LoggerFactory.getLogger(this::class.java)

    fun migrate() {
        logger.info("Migrating database at $jdbcUrl using schema: $schema")
        val flyway =
            Flyway.configure()
                .dataSource(jdbcUrl, jdbcUser, jdbcPassword)
                .locations("classpath:db/migration/$schema")
                .schemas(schema)
                .defaultSchema(schema)
                .createSchemas(true)
                .load()

        flyway.migrate()
        logger.info("Database migration complete for schema $schema")
    }

    companion object {
        fun of(cfg: JsonObject, schema: String): DbMigrator {
            val jdbcUrl = cfg.getString(DbConstants.Env.JDBC_URL)
            val jdbcUser = cfg.getString(DbConstants.Env.JDBC_USER)
            val jdbcPassword = cfg.getString(DbConstants.Env.JDBC_PASSWORD)
            return DbMigrator(jdbcUrl, jdbcUser, jdbcPassword, schema)
        }
    }
}
