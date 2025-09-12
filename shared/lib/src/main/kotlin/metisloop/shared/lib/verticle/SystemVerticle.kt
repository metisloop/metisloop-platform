package metisloop.shared.lib.verticle

import io.vertx.core.json.JsonObject

class SystemVerticle : BaseVerticle() {

    override fun resolveAddress(config: JsonObject) = myVerticleId()

    override suspend fun onStarted(config: JsonObject) {
        super.onStarted(config)
        notifySlack("${appName()} started", ":white_check_mark:")
    }
}
