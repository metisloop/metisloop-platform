package metisloop.shared.lib.app

import com.google.common.base.Stopwatch
import com.zaxxer.hikari.HikariDataSource
import io.vertx.config.ConfigRetriever
import io.vertx.config.ConfigRetrieverOptions
import io.vertx.config.ConfigStoreOptions
import io.vertx.core.Vertx
import io.vertx.core.VertxOptions
import io.vertx.core.json.JsonObject
import java.lang.AutoCloseable
import java.util.concurrent.TimeUnit
import metisloop.shared.lib.SharedConst
import metisloop.shared.lib.SharedConst.Env
import metisloop.shared.lib.ext.get
import metisloop.shared.lib.verticle.SlackVerticle
import metisloop.shared.lib.verticle.notifySlack
import okhttp3.OkHttpClient
import org.slf4j.Logger
import org.slf4j.LoggerFactory

abstract class App(val vertxOptions: VertxOptions) : AutoCloseable {

    protected lateinit var vertx: Vertx
    protected val logger: Logger = LoggerFactory.getLogger(this::class.java)

    private val appClients = mutableSetOf<AppClient>()
    private val dataSources = mutableSetOf<HikariDataSource>()

    fun start(vararg options: ConfigStoreOptions): Vertx {
        val eventLoopThreads = vertxOptions.eventLoopPoolSize
        val workerThreads = vertxOptions.workerPoolSize
        logger.info(
            "Starting Application with $eventLoopThreads event loop threads and $workerThreads worker threads"
        )
        vertx = Vertx.vertx(this.vertxOptions)
        val retrieverOption = ConfigRetrieverOptions()
        retrieverOption.addStore(createFileConfigStore(SharedConst.Config.SERVICE_CONFIG))
        options.forEach { option -> retrieverOption.addStore(option) }
        options.forEach { option -> logger.info("Config store loaded: ${option.type}") }
        val configRetriever = ConfigRetriever.create(vertx, retrieverOption)
        val config = configRetriever.config.toCompletionStage().toCompletableFuture().get()

        beforeApp(config)

        val builder = AppBuilder.from(vertx, config)

        if (
            config.containsKey(Env.SLACK_WEBHOOK_NOTIFICATIONS) &&
                config.containsKey(Env.SLACK_WEBHOOK_ALERTS)
        ) {
            val notifications = config.getString(Env.SLACK_WEBHOOK_NOTIFICATIONS)
            val alerts = config.getString(Env.SLACK_WEBHOOK_ALERTS)
            logger.info("Slack notifications enabled")
            val okHttpClient = OkHttpClient.Builder().retryOnConnectionFailure(true).build()
            builder.addWorker { SlackVerticle(okHttpClient, notifications, alerts) }
        }

        buildApp(builder, vertx, config)

        val sw = Stopwatch.createStarted()
        builder.start()
        sw.stop()

        logger.info("System started in ${sw.elapsed(TimeUnit.MILLISECONDS)} millis")
        Runtime.getRuntime().addShutdownHook(Thread { close() })

        notifyAppStarted()

        return vertx
    }

    private fun notifyAppStarted() {
        val serviceName = AppManifest.details.serviceName
        val version = AppManifest.details.serverVersion
        notifySlack(
            vertx.eventBus(),
            "::white_check_mark: $serviceName started with version $version",
        )
    }

    fun <C : AppClient> registerClient(block: () -> C): C {
        val client = block()
        appClients.add(client)
        return client
    }

    override fun close() {
        logger.info("Stopping App clients")
        appClients.forEach { it.close() }
        logger.info("Stopping Data sources")
        dataSources.forEach { it.close() }
        logger.info("Stopping App")
        vertx.close().get()
    }

    open fun beforeApp(cfg: JsonObject) {
        // Override in subclass if needed
    }

    abstract fun buildApp(builder: AppBuilder, vertx: Vertx, cfg: JsonObject)
}
