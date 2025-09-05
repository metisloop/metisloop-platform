package metisloop.shared.tools.server

import java.time.Duration
import org.testcontainers.containers.PostgreSQLContainer
import org.testcontainers.containers.wait.strategy.Wait

class KPostgreSQLContainer(imageName: String) :
    PostgreSQLContainer<KPostgreSQLContainer>(imageName)

class DbServer(val version: String = "17.0") {

    private lateinit var postgresContainer: PostgreSQLContainer<KPostgreSQLContainer>

    fun start(): DbServer {
        val postgresContainer =
            KPostgreSQLContainer("postgres:${version}")
                .withDatabaseName("metisloop")
                .withUsername("metisloop")
                .withPassword("metisloop")
                .waitingFor(Wait.forListeningPort().withStartupTimeout(Duration.ofMinutes(2)))
        postgresContainer.start()
        this.postgresContainer = postgresContainer
        return this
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
