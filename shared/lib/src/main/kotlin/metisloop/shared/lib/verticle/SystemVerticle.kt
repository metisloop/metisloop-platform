package metisloop.shared.lib.verticle

import io.vertx.core.json.JsonObject
import metisloop.shared.lib.app.AppManifest

class SystemVerticle : BaseVerticle() {

    override fun resolveAddress(config: JsonObject) = myVerticleId()

    override suspend fun onStarted(config: JsonObject) {
        super.onStarted(config)

        notifyAppStarted()
    }

    private fun notifyAppStarted() {
        val serviceName = AppManifest.details.serviceName
        val version = AppManifest.details.serverVersion
        notifySlack("$serviceName started with version $version", ":white_check_mark:")
    }
}
