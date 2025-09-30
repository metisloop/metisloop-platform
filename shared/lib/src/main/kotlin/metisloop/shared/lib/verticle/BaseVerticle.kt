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

@Suppress("UNCHECKED_CAST")
abstract class BaseVerticle(private val verticleCtx: VerticleContext = VerticleContext.DEFAULT) :
    CoroutineVerticle() {

    private val logger = LoggerFactory.getLogger(this::class.java)
    private val messageHandlers =
        mutableMapOf<Class<*>, suspend (Message<GeneratedMessage>) -> Unit>()
    private lateinit var verticleAddresses: List<String>
    private lateinit var eventBus: EventBus
    private lateinit var appName: String

    override suspend fun start() {
        super.start()
        try {
            appName = resolveAppName()
            eventBus = vertx.eventBus()

            onStarted(config)
            logInfo("Started verticle: $myVerticleName")

            verticleAddresses = resolveAddresses(config)
            registerMessageHandlers()

            subscribeVerticleAddress(myVerticleId())
            verticleAddresses.forEach(::subscribeVerticleAddress)
        } catch (e: Exception) {
            logError("Error starting verticle: $myVerticleName", e)
            throw e
        }
    }

    protected fun subscribeVerticleAddress(address: String) {
        eventBus.localConsumer<GeneratedMessage>(address) { msg -> launch { processMessage(msg) } }
        logInfo("Registered verticle address: $address")
    }

    private suspend fun processMessage(msg: Message<GeneratedMessage>) {
        val sw = Stopwatch.createStarted()
        val msgClass = msg.body()::class.java

        try {
            messageHandlers[msgClass]?.invoke(msg)
                ?: run {
                    logError("No handler for message ${msgClass.simpleName}")
                    msg.replyAddress()?.let { msg.fail(500, "Handler not found") }
                }
        } catch (e: InvocationTargetException) {
            handleInvocationException(e, msg)
        } catch (e: Exception) {
            logError("Error processing message ${msgClass.simpleName}", e)
            msg.replyAddress()?.let { msg.fail(500, e.message) }
        } finally {
            sw.stop()
            logInfo("Message ${msgClass.simpleName} processed in ${sw.elapsed().toMillis()} ms")
        }
    }

    private fun handleInvocationException(
        e: InvocationTargetException,
        msg: Message<GeneratedMessage>,
    ) {
        if (msg.replyAddress() == null) return

        val statusError =
            when (val cause = e.targetException) {
                is ValidationException ->
                    responseStatusError { status = validationFailedStatus(cause.message!!) }
                is NotFoundException ->
                    responseStatusError { status = notFoundStatus(cause.message!!) }
                is InternalErrorException ->
                    responseStatusError { status = internalErrorStatus(cause.message!!) }
                is ResponseStatusException -> responseStatusError { status = cause.errorStatus }
                else -> {
                    logError("Unexpected exception", e)
                    responseStatusError { status = internalErrorStatus() }
                }
            }

        msg.reply(statusError)
    }

    private fun registerMessageHandlers() {
        this::class
            .memberFunctions
            .filter { it.hasAnnotation<MessageHandler>() }
            .forEach { fn ->
                require(fn.parameters.size == 2) {
                    "Message handler must have one parameter Message<T>: ${fn.name}"
                }

                val messageType =
                    getMessageType(fn)
                        ?: error("Cannot determine message type for function: ${fn.name}")

                messageHandlers[messageType] = createHandler(fn)
            }
    }

    private fun createHandler(fn: KFunction<*>): suspend (Message<*>) -> Unit = { msg ->
        if (fn.isSuspend) fn.callSuspend(this, msg) else fn.call(this, msg)
    }

    @OptIn(ExperimentalStdlibApi::class)
    private fun getMessageType(fn: KFunction<*>): Class<*>? {
        val paramType = fn.parameters[1].type.javaType as? ParameterizedType ?: return null
        val typeArg = paramType.actualTypeArguments.firstOrNull() ?: return null

        return when (typeArg) {
            is Class<*> -> typeArg
            is TypeVariable<*> -> resolveTypeVariable(typeArg, this::class.java)
            else -> null
        }
    }

    private fun resolveTypeVariable(variable: TypeVariable<*>, clazz: Class<*>): Class<*>? {
        var current: Class<*>? = clazz
        while (current != null) {
            val superType = current.genericSuperclass
            if (superType is ParameterizedType) {
                val raw = superType.rawType as? Class<*> ?: return null
                val index = raw.typeParameters.indexOfFirst { it.name == variable.name }
                if (index != -1) {
                    val actual = superType.actualTypeArguments[index]
                    return (actual as? Class<*>)
                        ?: (actual as? ParameterizedType)?.rawType as? Class<*>
                }
            }
            current = current.superclass
        }
        return null
    }

    protected fun notifySlack(message: String, icon: String = ":information_source:") {
        logInfo(message)
        notifySlack(vertx.eventBus(), slackMessage(icon, message))
    }

    protected fun alertSlack(message: String, icon: String = ":exclamation:") {
        alertSlack(vertx.eventBus(), slackMessage(icon, message))
    }

    private fun slackMessage(icon: String, message: String) = "$icon [$appName] $message"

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
        val delay = java.time.Duration.between(LocalDateTime.now(), dateTime)
        if (!delay.isPositive) {
            logInfo("Scheduled time is past or now, skipping event: $event")
            return
        }
        scheduleOnce(delay.toKotlinDuration(), event)
    }

    protected fun schedulePeriodic(
        interval: Duration,
        event: GeneratedMessage,
        initialDelay: Duration = (-1).seconds,
    ) {
        if (verticleCtx.disableTimers) {
            logInfo("Timers disabled, skipping periodic event: $event")
            return
        }
        if (!initialDelay.isNegative()) {
            logInfo("Scheduling event: $event with initial delay: $initialDelay")
            scheduleOnce(initialDelay, event)
        }
        vertx.setPeriodic(interval.inWholeMilliseconds) { eventBus.send(myVerticleId(), event) }
    }

    protected suspend fun <RES : GeneratedMessage> request(
        address: String,
        request: GeneratedMessage,
    ): RES {
        val response = vertx.eventBus().request<GeneratedMessage>(address, request).coAwait().body()
        if (response is ResponseStatusError) throw ResponseStatusException(response.status)
        return response as RES
    }

    protected fun send(address: String, request: GeneratedMessage) =
        vertx.eventBus().send(address, request)

    protected fun publish(address: String, request: GeneratedMessage) =
        vertx.eventBus().publish(address, request)

    fun addresses() = verticleAddresses

    protected abstract fun resolveAddresses(config: JsonObject): List<String>

    protected open suspend fun onStarted(config: JsonObject) {}

    fun appName() = appName

    fun myVerticleId() = deploymentID

    private val myVerticleName: String
        get() = this::class.simpleName ?: "lambda"

    protected open fun logInfo(message: String) = logger.info("[$myVerticleName]: $message")

    protected open fun logWarn(message: String) = logger.warn("[$myVerticleName]: $message")

    protected open fun logError(message: String, exception: Exception? = null) {
        alertSlack("$myVerticleName Error: $message")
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
