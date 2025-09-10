package metisloop.shared.lib.verticle

import io.vertx.core.DeploymentOptions
import io.vertx.core.ThreadingModel
import io.vertx.core.Verticle
import io.vertx.core.Vertx
import io.vertx.core.json.JsonObject
import io.vertx.kotlin.coroutines.coAwait
import kotlin.reflect.KClass
import kotlinx.coroutines.future.await
import org.slf4j.LoggerFactory

class VerticleManager(private val vertx: Vertx, val defaultConfig: JsonObject = JsonObject()) {
    private val logger = LoggerFactory.getLogger(VerticleManager::class.java)

    private val deploymentIds = mutableListOf<String>()

    val eventLoopVerticles = mutableListOf<VerticleDeployment<*>>()
    val workerVerticles = mutableListOf<VerticleDeployment<*>>()

    inline fun <reified T : Verticle> addEventLoop(
        instances: Int = 1,
        config: JsonObject = defaultConfig,
        noinline factory: () -> T,
    ) = apply { eventLoopVerticles += VerticleDeployment(factory, instances, T::class, config) }

    inline fun <reified T : Verticle> addWorker(
        instances: Int = 1,
        config: JsonObject = defaultConfig,
        noinline factory: () -> T,
    ) = apply { workerVerticles += VerticleDeployment(factory, instances, T::class, config) }

    suspend fun deployAll(): List<String> {
        val workerIds = deployGroup(workerVerticles, ThreadingModel.WORKER, "Worker")
        val eventLoopIds = deployGroup(eventLoopVerticles, ThreadingModel.EVENT_LOOP, "Event‑Loop")
        deploymentIds.addAll(workerIds + eventLoopIds)
        return workerIds + eventLoopIds
    }

    suspend fun undeployAll() {
        deploymentIds.forEach { deploymentId ->
            try {
                vertx.undeploy(deploymentId).coAwait()
                logger.info("✅ Verticle [$deploymentId] successfully undeployed")
            } catch (t: Throwable) {
                t.printStackTrace()
                logger.error("Failed to undeploy verticles", t)
            }
        }
    }

    private suspend fun deployGroup(
        list: List<VerticleDeployment<*>>,
        threadingModel: ThreadingModel,
        label: String,
    ): List<String> {
        val deploymentIds = mutableListOf<String>()

        for ((factory, count, type, config) in list) {
            logger.info("Deploying $label Verticle $type with $count instance(s)")
            val opts =
                DeploymentOptions()
                    .setConfig(config)
                    .setThreadingModel(threadingModel)
                    .setInstances(count)
            try {
                val deploymentId = vertx.deployVerticle(factory, opts).toCompletionStage().await()
                logger.info("✅ Successfully deployed $label Verticle $type with ID $deploymentId")
                deploymentIds += deploymentId
            } catch (e: Exception) {
                logger.error("❌ Failed to deploy $label Verticle $type", e)
            }
        }

        return deploymentIds
    }

    data class VerticleDeployment<T : Verticle>(
        val factory: () -> T,
        val count: Int,
        val type: KClass<T>,
        val config: JsonObject,
    )
}
