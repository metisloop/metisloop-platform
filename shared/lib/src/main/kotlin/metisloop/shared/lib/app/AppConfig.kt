package metisloop.shared.lib.app

import io.github.cdimascio.dotenv.dotenv
import io.vertx.config.ConfigStoreOptions
import io.vertx.config.spi.ConfigStore
import io.vertx.config.spi.ConfigStoreFactory
import io.vertx.core.Future
import io.vertx.core.Vertx
import io.vertx.core.buffer.Buffer
import io.vertx.core.json.JsonObject
import java.nio.file.Files
import java.nio.file.Paths

fun createEnvConfigStore(): ConfigStoreOptions = ConfigStoreOptions().setType("env")

fun createFileConfigStore(path: String): ConfigStoreOptions =
    ConfigStoreOptions().setType("file").setConfig(JsonObject().put("path", path))

fun createPropertiesConfigStore(properties: Map<String, Any>): ConfigStoreOptions =
    ConfigStoreOptions().setType("json").setConfig(properties.let(::JsonObject))

fun createJsonConfigStore(json: String): ConfigStoreOptions =
    ConfigStoreOptions().setType("json").setConfig(JsonObject(json))

fun createEnvFileStore(path: String): ConfigStoreOptions =
    ConfigStoreOptions().setType("file-env").setConfig(JsonObject().put("path", path))

fun createGrpcPortConfigStore(port: Int): ConfigStoreOptions =
    createJsonConfigStore("""{ "grpc_server": { "port": $port } }""")

fun createDotEnvConfigStore(): ConfigStoreOptions {
    val dotenv = dotenv {
        ignoreIfMissing = true
        ignoreIfMalformed = false
    }
    val config = JsonObject()
    dotenv.entries().forEach { entry -> config.put(entry.key, entry.value) }
    return ConfigStoreOptions().setType("json").setConfig(config)
}

class FileEnvConfigStoreFactory : ConfigStoreFactory {

    override fun name(): String = "file-env"

    override fun create(vertx: Vertx, configuration: JsonObject): ConfigStore {
        return FileEnvConfigStore(configuration)
    }

    private class FileEnvConfigStore(val config: JsonObject) : ConfigStore {

        override fun get(): Future<Buffer> {
            return try {
                val path = config.getString("path", "config.json")

                // Try to read from classpath first, then filesystem
                val content =
                    try {
                        // Try classpath resource
                        val resource =
                            this::class.java.classLoader.getResourceAsStream(path)
                                ?: throw java.io.FileNotFoundException("Resource not found: $path")
                        resource.use { it.readBytes().toString(Charsets.UTF_8) }
                    } catch (e: Exception) {
                        // Fallback to filesystem
                        Files.readString(Paths.get(path))
                    }

                val json = JsonObject(content)
                val interpolated = interpolateEnv(json, config)
                Future.succeededFuture(interpolated.toBuffer())
            } catch (t: Throwable) {
                Future.failedFuture(t)
            }
        }

        override fun close(): Future<Void?>? {
            return Future.succeededFuture(null)
        }

        private fun interpolateEnv(json: JsonObject, resolverConfig: JsonObject): JsonObject {
            val result = JsonObject()
            json.forEach { (key, value) ->
                when (value) {
                    is JsonObject -> result.put(key, interpolateEnv(value, resolverConfig))
                    is String -> result.put(key, interpolateString(value, resolverConfig))
                    else -> result.put(key, value)
                }
            }
            return result
        }

        private fun interpolateString(value: String, resolverConfig: JsonObject): String {
            val regex = "\\$\\{([^:}]+)(?::([^}]*))?\\}".toRegex()
            return regex.replace(value) { match ->
                val envKey = match.groupValues[1]
                val defaultValue = match.groupValues.getOrNull(2) ?: ""
                System.getenv(envKey) ?: System.getProperty(envKey) ?: defaultValue
            }
        }
    }
}
