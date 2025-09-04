package metisloop.shared.tools.db

import java.io.File
import metisloop.shared.tools.server.DbServer

fun databaseDump(targetFile: String, schemas: List<String> = listOf("public")) {
    val dbServer = DbServer()
    dbServer.start()
    1
    try {
        val migrator =
            DbMigrator(
                jdbcUrl = dbServer.jdbcUrl(),
                jdbcUser = dbServer.username(),
                jdbcPassword = dbServer.password(),
            )

        migrator.migrate()

        // Generate pg_dump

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
                ) +
                    schemas.flatMap { listOf("--schema", it) } +
                    listOf(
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

fun main() {
    databaseDump("shared/tools/src/main/resources/db/db_dump.sql")
}
