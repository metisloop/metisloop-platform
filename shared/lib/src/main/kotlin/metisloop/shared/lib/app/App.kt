package metisloop.shared.lib.app

import com.google.common.base.Stopwatch
import io.vertx.config.ConfigRetriever
import io.vertx.config.ConfigRetrieverOptions
import io.vertx.config.ConfigStoreOptions
import io.vertx.core.Vertx
import io.vertx.core.VertxOptions
import io.vertx.core.json.JsonObject
import java.lang.AutoCloseable
import java.util.concurrent.TimeUnit
import metisloop.shared.lib.SharedConst
import metisloop.shared.lib.ext.get
import org.slf4j.Logger
import org.slf4j.LoggerFactory

abstract class App(val vertxOptions: VertxOptions) : AutoCloseable {

    protected lateinit var vertx: Vertx
    protected val logger: Logger = LoggerFactory.getLogger(this::class.java)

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
        buildApp(builder, vertx, config)

        val sw = Stopwatch.createStarted()
        builder.start()
        sw.stop()

        logger.info("System started in ${sw.elapsed(TimeUnit.MILLISECONDS)} millis")
        Runtime.getRuntime().addShutdownHook(Thread { close() })
        return vertx
    }

    override fun close() {
        logger.info("Stopping Application")
        vertx.close().get()
    }

    open fun beforeApp(cfg: JsonObject) {
        // Override in subclass if needed
    }

    abstract fun buildApp(builder: AppBuilder, vertx: Vertx, cfg: JsonObject)
}
