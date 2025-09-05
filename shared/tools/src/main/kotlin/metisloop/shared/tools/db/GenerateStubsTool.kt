package metisloop.shared.tools.db

import kotlin.String
import metisloop.shared.tools.server.DbServer
import org.slf4j.LoggerFactory

fun main(args: Array<String>) {

    val logger = LoggerFactory.getLogger("GenerateDbStubs")

    if (args.size < 3) {
        logger.error("Usage: GenerateStubsTool <package> <outputDir> <schema>")
        return
    }

    val packageName = args[0]
    val outputDir = args[1]
    val schema = args[2]

    logger.info("Generating DB Stubs")

    val start = System.currentTimeMillis()

    logger.info("Starting database server and run migration .. ")
    val databaseServer = DbServer().start()

    logger.info("Running Migration ")
    DbMigrator(
            databaseServer.jdbcUrl(),
            databaseServer.username(),
            databaseServer.password(),
            schema,
        )
        .migrate()

    logger.info("Generating stubs")
    DbStubGenerator(
            databaseServer.jdbcUrl(),
            databaseServer.username(),
            databaseServer.password(),
            packageName,
            outputDir,
            listOf(schema),
        )
        .generate()

    logger.info("Shutting down database server")
    databaseServer.stop()

    logger.info("DB Stubs generated in ${System.currentTimeMillis() - start} ms")
}
