package metisloop.shared.tools.db

import metisloop.shared.tools.server.DbServer
import org.slf4j.LoggerFactory
import kotlin.String

fun main(args: Array<String>) {

    val logger = LoggerFactory.getLogger("GenerateDbStubs")

    if (args.size < 2) {
        logger.error("Usage: GenerateStubsTool <package> <outputDir>")
        return
    }

    val packageName = args[0]
    val outputDir = args[1]

    logger.info("Generating DB Stubs")

    val start = System.currentTimeMillis()

    logger.info("Starting database server and run migration .. ")
    val databaseServer = DbServer()
    databaseServer.start()

    logger.info("Generating stubs")
    DbStubGenerator(
            databaseServer.jdbcUrl(),
            databaseServer.username(),
            databaseServer.password(),
            packageName,
            outputDir,
        listOf("public")
        )
        .generate()

    logger.info("Shutting down database server")
    databaseServer.stop()

    logger.info("DB Stubs generated in ${System.currentTimeMillis() - start} ms")
}
