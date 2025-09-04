package metisloop.shared.tools.server

import java.time.Duration
import metisloop.shared.tools.db.DbMigrator
import org.testcontainers.containers.PostgreSQLContainer
import org.testcontainers.containers.wait.strategy.Wait

class KPostgreSQLContainer(imageName: String) :
    PostgreSQLContainer<KPostgreSQLContainer>(imageName)

class DbServer(val version: String = "16.0") {

    private lateinit var postgresContainer: PostgreSQLContainer<KPostgreSQLContainer>

    fun start(applyMigrations: Boolean = true, schema: String = "public") {
        val postgresContainer =
            KPostgreSQLContainer("postgres:${version}")
                .withDatabaseName("metisloop")
                .withUsername("metisloop")
                .withPassword("metisloop")
                .waitingFor(Wait.forListeningPort().withStartupTimeout(Duration.ofMinutes(2)))
        postgresContainer.start()
        this.postgresContainer = postgresContainer
        if (applyMigrations) {
            DbMigrator(
                    postgresContainer.jdbcUrl,
                    postgresContainer.username,
                    postgresContainer.password,
                    schema,
                )
                .migrate()
        }
    }

    fun jdbcUrl(): String = postgresContainer.jdbcUrl

    fun username() = postgresContainer.username

    fun password() = postgresContainer.password

    fun dbName() = postgresContainer.databaseName

    fun host() = postgresContainer.host

    fun port() = postgresContainer.firstMappedPort

    fun stop() {
        postgresContainer.stop()
    }
}
