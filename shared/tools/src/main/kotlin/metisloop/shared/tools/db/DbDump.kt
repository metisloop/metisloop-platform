package metisloop.shared.tools.db

import java.io.File
import metisloop.shared.tools.server.DbServer

fun databaseDump(targetFile: String, schema: String) {
    val dbServer = DbServer()
    dbServer.start()
    try {
        val migrator =
            DbMigrator(
                jdbcUrl = dbServer.jdbcUrl(),
                jdbcUser = dbServer.username(),
                jdbcPassword = dbServer.password(),
                schema,
            )

        migrator.migrate()

        val dumpFile = File(targetFile)
        dumpFile.parentFile.mkdirs() // Ensure the directory exists

        val processBuilder =
            ProcessBuilder(
                listOf(
                    "pg_dump",
                    "--host",
                    dbServer.host(),
                    "--port",
                    "${dbServer.port()}",
                    "--username",
                    dbServer.username(),
                    "--dbname",
                    dbServer.dbName(),
                    "--no-password",
                    "--schema",
                    schema,
                    "--schema-only",
                    "--no-owner",
                    "--no-privileges",
                    "--file",
                    dumpFile.absolutePath,
                )
            )
        processBuilder.environment()["PGPASSWORD"] = dbServer.password()

        val process = processBuilder.start()
        val exitCode = process.waitFor()

        if (exitCode == 0) {
            println("Database dump created successfully at ${dumpFile.absolutePath}")
        } else {
            println("Failed to create database dump. Exit code: $exitCode")
            process.errorStream.bufferedReader().use { println(it.readText()) }
        }
    } catch (e: Exception) {
        e.printStackTrace()
    } finally {
        dbServer.stop()
    }
}
