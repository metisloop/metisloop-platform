package metisloop.shared.lib.verticle

import io.vertx.core.json.JsonObject

class SystemVerticle : BaseVerticle() {

    override fun resolveAddresses(config: JsonObject) = buildList { add(myVerticleId()) }

    override suspend fun onStarted(config: JsonObject) {
        super.onStarted(config)
        notifySlack("${appName()} started", ":white_check_mark:")
    }
}
