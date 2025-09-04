package metisloop.shared.tools.db

import org.jooq.codegen.GenerationTool
import org.jooq.meta.jaxb.Configuration
import org.jooq.meta.jaxb.Database
import org.jooq.meta.jaxb.Generate
import org.jooq.meta.jaxb.Generator
import org.jooq.meta.jaxb.Jdbc
import org.jooq.meta.jaxb.Logging
import org.jooq.meta.jaxb.SchemaMappingType
import org.jooq.meta.jaxb.Strategy
import org.jooq.meta.jaxb.Target
import org.slf4j.LoggerFactory

class DbStubGenerator(
    private val jdbcUrl: String,
    private val jdbcUser: String,
    private val jdbcPassword: String,
    private val targetPackage: String,
    private val targetDirectory: String,
) {

    private val logger = LoggerFactory.getLogger(this::class.java)

    fun generate(schemas: List<String> = listOf("public")) {
        logger.info("Generating jOOQ stubs for database at $jdbcUrl")
        val configuration = buildConfiguration(schemas)
        GenerationTool.generate(configuration)
        logger.info("jOOQ stubs generated successfully in $targetDirectory")
    }

    /** Builds the jOOQ configuration programmatically. */
    private fun buildConfiguration(schemas: List<String>): Configuration {
        return Configuration().apply {
            // Logging level for the generation process
            logging = Logging.WARN

            // Database connection details
            jdbc =
                Jdbc().apply {
                    driver = "org.postgresql.Driver" // Change if using a different database
                    url = jdbcUrl
                    user = jdbcUser
                    password = jdbcPassword
                }

            // Generator settings
            generator =
                Generator().apply {
                    name = "org.jooq.codegen.KotlinGenerator"
                    database =
                        Database().apply {
                            name = "org.jooq.meta.postgres.PostgresDatabase" // Change if using a
                            // different database
                            schemata =
                                schemas.map { SchemaMappingType().apply { inputSchema = it } }
                        }
                    generate =
                        Generate().apply {
                            isDeprecated = false
                            isRecords = true
                            isImmutablePojos = false
                            isFluentSetters = false
                            isKotlinNotNullRecordAttributes = false
                        }
                    target =
                        Target().apply {
                            packageName = targetPackage
                            directory = targetDirectory
                        }
                    strategy =
                        Strategy().apply { name = "org.jooq.codegen.DefaultGeneratorStrategy" }
                }
        }
    }
}
