package metisloop.shared.lib.app

import io.github.cdimascio.dotenv.dotenv
import io.vertx.config.ConfigStoreOptions
import io.vertx.core.json.JsonObject

fun createEnvConfigStore(): ConfigStoreOptions = ConfigStoreOptions().setType("env")

fun createFileConfigStore(path: String): ConfigStoreOptions =
    ConfigStoreOptions().setType("file").setConfig(JsonObject().put("path", path))

fun createPropertiesConfigStore(properties: Map<String, Any>): ConfigStoreOptions =
    ConfigStoreOptions().setType("json").setConfig(properties.let(::JsonObject))

fun createJsonConfigStore(json: String): ConfigStoreOptions =
    ConfigStoreOptions().setType("json").setConfig(JsonObject(json))

fun createGrpcPortConfigStore(port: Int): ConfigStoreOptions =
    createJsonConfigStore("""{ "grpc_server": { "port": $port } }""")

fun createDotEnvConfigStore(): ConfigStoreOptions {
    val dotenv = dotenv {
        ignoreIfMissing = false
        ignoreIfMalformed = false
    }

    val config = JsonObject()
    dotenv.entries().forEach { entry -> config.put(entry.key, entry.value) }

    return ConfigStoreOptions().setType("json").setConfig(config)
}
