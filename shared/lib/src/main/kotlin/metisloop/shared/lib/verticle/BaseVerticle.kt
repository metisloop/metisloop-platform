package metisloop.shared.lib.verticle

import com.google.common.base.Stopwatch
import com.google.protobuf.GeneratedMessage
import io.vertx.core.eventbus.EventBus
import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import io.vertx.kotlin.coroutines.CoroutineVerticle
import io.vertx.kotlin.coroutines.coAwait
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.ParameterizedType
import java.lang.reflect.TypeVariable
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit
import kotlin.reflect.KFunction
import kotlin.reflect.full.callSuspend
import kotlin.reflect.full.hasAnnotation
import kotlin.reflect.full.memberFunctions
import kotlin.reflect.javaType
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.toKotlinDuration
import kotlinx.coroutines.launch
import metisloop.shared.lib.ResponseStatusError
import metisloop.shared.lib.SharedConst
import metisloop.shared.lib.app.AppManifest
import metisloop.shared.lib.ext.internalErrorStatus
import metisloop.shared.lib.ext.notFoundStatus
import metisloop.shared.lib.ext.validationFailedStatus
import metisloop.shared.lib.lang.InternalErrorException
import metisloop.shared.lib.lang.NotFoundException
import metisloop.shared.lib.lang.ResponseStatusException
import metisloop.shared.lib.lang.ValidationException
import metisloop.shared.lib.responseStatusError
import org.slf4j.LoggerFactory

@Suppress("", "UNCHECKED_CAST")
abstract class BaseVerticle(private val verticleCtx: VerticleContext = VerticleContext.DEFAULT) :
    CoroutineVerticle() {
    private val logger = LoggerFactory.getLogger(this::class.java)
    private val messageHandlers = mutableMapOf<Class<*>, suspend (Message<*>) -> Unit>()
    private lateinit var verticleAddresses: List<String>
    private lateinit var eventBus: EventBus
    private lateinit var appName: String

    override suspend fun start() {
        super.start()
        try {
            appName = resolveAppName()
            eventBus = vertx.eventBus()

            onStarted(config)
            logInfo("Started verticle: ${myVerticleName()}")

            verticleAddresses = resolveAddresses(config)

            registerMessageHandlers()
            subscribeVerticleAddress(myVerticleId())
            verticleAddresses.forEach { subscribeVerticleAddress(it) }
        } catch (e: Exception) {
            logError("Error starting verticle: ${myVerticleName()}", e)
            throw e
        }
    }

    protected fun subscribeVerticleAddress(address: String) {
        eventBus.localConsumer<Message<GeneratedMessage>>(address) { msg ->
            launch { processMessage(msg) }
        }
        logInfo("Registered verticle address: $address")
    }

    protected fun logger() = logger

    private suspend fun processMessage(msg: Message<*>) {
        val sw = Stopwatch.createStarted()
        val msgClass = msg.body()::class.java
        try {
            messageHandlers[msgClass]?.invoke(msg)
                ?: run {
                    logError(
                        "[${this::class.simpleName}] No handler for message ${msgClass.simpleName}"
                    )
                    msg.replyAddress()?.run { msg.fail(500, "Handler not found") }
                }
        } catch (e: InvocationTargetException) {
            if (msg.replyAddress() == null) {
                return
            }
            val responseStatusError =
                when (val te = e.targetException) {
                    is ValidationException -> {
                        responseStatusError { this.status = validationFailedStatus(te.message!!) }
                    }
                    is NotFoundException -> {
                        responseStatusError { this.status = notFoundStatus(te.message!!) }
                    }
                    is InternalErrorException -> {
                        responseStatusError { this.status = internalErrorStatus(te.message!!) }
                    }
                    is ResponseStatusException -> {
                        responseStatusError { this.status = te.errorStatus }
                    }
                    else -> {
                        logError("Unexpected exception received", e)
                        responseStatusError { this.status = internalErrorStatus() }
                    }
                }
            msg.reply(responseStatusError)
        } catch (e: Exception) {
            logError("Error processing message ${msgClass.simpleName}", e)
            msg.replyAddress()?.run { msg.fail(500, e.message) }
        } finally {
            logInfo(
                "Message ${msgClass.simpleName} processing took: ${sw.elapsed(TimeUnit.MILLISECONDS)} ms"
            )
        }
    }

    private fun registerMessageHandlers() {
        this::class
            .memberFunctions
            .filter { it.hasAnnotation<MessageHandler>() }
            .forEach { function ->
                if (function.parameters.size != 2) {
                    throw IllegalArgumentException(
                        "Message handler function must have a single parameter Message<T>: ${function.name}"
                    )
                }
                val messageType =
                    getMessageType(function)
                        ?: throw IllegalArgumentException(
                            "Cannot determine message type for function: ${function.name}"
                        )
                messageHandlers[messageType] = createHandler(function)
            }
    }

    private fun createHandler(function: KFunction<*>): suspend (Message<*>) -> Unit = { msg ->
        if (function.isSuspend) {
            function.callSuspend(this, msg)
        } else {
            function.call(this, msg)
        }
    }

    @OptIn(ExperimentalStdlibApi::class)
    private fun getMessageType(function: KFunction<*>): Class<*>? {
        val parameterized =
            function.parameters[1].type.javaType as? ParameterizedType ?: return null

        val typeArg = parameterized.actualTypeArguments.firstOrNull() ?: return null

        return when (typeArg) {
            is Class<*> -> typeArg // concrete type, e.g. GraphContext
            is TypeVariable<*> -> resolveTypeVariable(typeArg, this::class.java)
            else -> null
        }
    }

    private fun resolveTypeVariable(variable: TypeVariable<*>, concreteClass: Class<*>): Class<*>? {
        var current: Class<*>? = concreteClass

        while (current != null) {
            val superType = current.genericSuperclass
            if (superType is ParameterizedType) {
                val rawType = superType.rawType as? Class<*> ?: return null
                val typeParams = rawType.typeParameters
                val index = typeParams.indexOfFirst { it.name == variable.name }
                if (index != -1) {
                    val actualArg = superType.actualTypeArguments[index]
                    return (actualArg as? Class<*>)
                        ?: (actualArg as? ParameterizedType)?.rawType as? Class<*>
                }
            }
            current = current.superclass
        }

        return null
    }

    protected fun notifySlack(message: String, icon: String = ":information_source:") {
        logInfo(message)
        notifySlack(vertx.eventBus(), prepareSlackMessage(icon, message))
    }

    protected fun alertSlack(message: String, icon: String = ":exclamation:") {
        alertSlack(vertx.eventBus(), prepareSlackMessage(icon, message))
    }

    private fun prepareSlackMessage(icon: String, message: String) =
        StringBuilder()
            .apply {
                append("$icon ")
                append("[$appName] ")
                append(message)
            }
            .toString()

    protected fun scheduleOnce(delay: Duration, event: GeneratedMessage) {
        if (verticleCtx.disableTimers) {
            logInfo("Timers disabled, skipping scheduled event: $event")
            return
        }
        vertx.setTimer(delay.inWholeMilliseconds) { eventBus.send(myVerticleId(), event) }
    }

    protected fun scheduleOnceAt(dateTime: LocalDateTime, event: GeneratedMessage) {
        if (verticleCtx.disableTimers) {
            logInfo("Timers disabled, skipping scheduled event: $event")
            return
        }
        val now = LocalDateTime.now()
        val delay = java.time.Duration.between(now, dateTime)
        if (delay.isNegative || delay.isZero) {
            logInfo("Scheduled time is in the past or now, skipping scheduled event: $event")
            return
        }
        scheduleOnce(delay.toKotlinDuration(), event)
    }

    protected fun schedulePeriodic(
        scheduledDelay: Duration,
        event: GeneratedMessage,
        initialDelay: Duration = (-1).seconds,
    ) {
        if (verticleCtx.disableTimers) {
            logInfo("Timers disabled, skipping scheduled event: $event")
            return
        }
        if (!initialDelay.isNegative()) {
            logInfo("Scheduling event: $event with initial delay: $initialDelay")
            scheduleOnce(initialDelay, event)
        }

        vertx.setPeriodic(scheduledDelay.inWholeMilliseconds) {
            eventBus.send(myVerticleId(), event)
        }
    }

    protected suspend fun <RES : GeneratedMessage> request(
        address: String,
        request: GeneratedMessage,
    ): RES {
        val response = vertx.eventBus().request<GeneratedMessage>(address, request).coAwait().body()
        if (response is ResponseStatusError) {
            throw ResponseStatusException(response.status)
        }
        return response as RES
    }

    protected fun send(address: String, request: GeneratedMessage) {
        vertx.eventBus().send(address, request)
    }

    protected fun publish(address: String, request: GeneratedMessage) {
        vertx.eventBus().publish(address, request)
    }

    fun addresses() = this.verticleAddresses

    protected abstract fun resolveAddresses(config: JsonObject): List<String>

    protected open suspend fun onStarted(config: JsonObject) {}

    fun appName() = appName

    fun myVerticleId() = deploymentID

    private fun myVerticleName(): String? = this::class.simpleName ?: "lambda"

    protected open fun logInfo(message: String) = logger.info("[${myVerticleName()}]:  $message")

    protected open fun logWarn(message: String) = logger.warn("[${myVerticleName()}]:  $message")

    protected open fun logError(message: String, exception: Exception? = null) {
        alertSlack("${myVerticleName()} Error: $message")
        logger.error(message, exception)
    }

    private fun resolveAppName(): String =
        config.getString(SharedConst.Env.APP_NAME, AppManifest.details.serviceName)
}

data class VerticleContext(val disableTimers: Boolean) {

    companion object {
        val DEFAULT = VerticleContext(false)
        val DISABLE_TIMERS = VerticleContext(true)
    }
}

@Target(AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.RUNTIME)
annotation class MessageHandler
