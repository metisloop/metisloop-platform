package metisloop.services.persona.app

import io.vertx.core.Vertx
import io.vertx.core.VertxOptions
import io.vertx.core.json.JsonObject
import metisloop.services.persona.app.PersonaConst.Config.APP_CONFIG
import metisloop.services.persona.app.api.PersonaReadVerticle
import metisloop.services.persona.app.api.PersonaService
import metisloop.services.persona.app.api.PersonaWriteVerticle
import metisloop.shared.lib.app.App
import metisloop.shared.lib.app.AppBuilder
import metisloop.shared.lib.app.createEnvConfigStore
import metisloop.shared.lib.app.createFileConfigStore

class PersonaServiceApp(vertxOptions: VertxOptions = VertxOptions()) : App(vertxOptions) {

    override fun buildApp(builder: AppBuilder, vertx: Vertx, cfg: JsonObject) {
        builder.apply {
            addWorker { PersonaWriteVerticle() }
            addWorker { PersonaReadVerticle() }
            addGrpcService(PersonaService(vertx.eventBus()))
        }
    }
}

fun main() {
    val options: VertxOptions = VertxOptions().setEventLoopPoolSize(5).setWorkerPoolSize(10)
    val adapter = PersonaServiceApp(options)
    adapter.start(createEnvConfigStore(), createFileConfigStore(APP_CONFIG))
}
