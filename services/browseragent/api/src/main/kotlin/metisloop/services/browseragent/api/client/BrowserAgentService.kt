package metisloop.services.browseragent.api.client

import metisloop.services.browseragent.api.AgentEvent
import metisloop.services.browseragent.api.SensitiveCredentialsKt
import metisloop.services.browseragent.api.runAgentRequest
import metisloop.services.browseragent.api.sensitiveCredentials
import metisloop.services.browseragent.api.startAgentRequest
import metisloop.services.browseragent.api.stopAgentRequest
import metisloop.shared.lib.ext.isStringType
import metisloop.shared.lib.ext.isUnit
import metisloop.shared.lib.ext.requireSuccess
import metisloop.shared.lib.ext.toJsonSchema
import metisloop.shared.lib.ext.toStruct
import metisloop.shared.lib.ext.toType
import metisloop.shared.lib.model.ModelNames
import metisloop.shared.proto.ModelProvider

class BrowserAgentService(
    val client: BrowserAgentServiceClient,
    val defaultAgentOptions: AgentOptions = AgentOptions(),
) {

    fun startAgent(
        agentOptions: AgentOptions = defaultAgentOptions,
        sensitiveCredentials: List<SensitiveDataCredentials>? = null,
    ): String {
        val request = startAgentRequest {
            this.modelVendor = agentOptions.modelProvider
            this.modelName = agentOptions.modelName
            this.includeAssets = agentOptions.includeAssets
            this.headlessMode = agentOptions.headlessMode
            this.recordSession = agentOptions.recordSession
            this.maxRunSteps = agentOptions.maxRunSteps
            agentOptions.extendSystemPrompt?.let { this.extendSystemPrompt = it }
            agentOptions.overrideSystemPrompt?.let { this.overrideSystemPrompt = it }
            agentOptions.extendStepPrompt?.let { this.extendStepPrompt = it }
            agentOptions.initialUrl?.let { this.initialUrl = it }
            sensitiveCredentials?.forEach { credentialsForDomain ->
                this.sensitiveCredentials.add(
                    sensitiveCredentials {
                        url = credentialsForDomain.url
                        credentialsForDomain.credentials.forEach { (key, value) ->
                            this.credentials.add(
                                SensitiveCredentialsKt.sensitiveCredential {
                                    this.key = key
                                    this.value = value
                                }
                            )
                        }
                    }
                )
            }
        }

        val response = client.startAgent(request)

        response.status.requireSuccess("Failed to create agent")

        return response.sessionId
    }

    inline fun <reified T : Any> runAgent(sessionId: String, runPrompt: String): AgentRunResult<T> {
        val eventStream = streamRunAgent<T>(sessionId, runPrompt)
        val progressEvents = mutableListOf<AgentEvent.AgentRunStepCompleted>()
        var taskCompleted = false
        val runId = ""
        var result: T? = null
        var gifUrl: String? = null

        // Collect events from the stream
        for (event in eventStream) {
            when {
                event.hasRunStepCompleted() -> {
                    progressEvents.add(event.runStepCompleted)
                }
                event.hasRunCompleted() -> {
                    taskCompleted = event.runCompleted.taskCompleted
                    if (event.runCompleted.hasGifUrl()) {
                        gifUrl = event.runCompleted.gifUrl
                    }

                    // Use extension function for type-safe result extraction
                    result = event.runCompleted.getTypedResult<T>()
                    break
                }
                event.hasRunFailed() -> {
                    val status = event.runFailed.status
                    throw RuntimeException("Agent run failed: ${status.errorMessage}")
                }
            }
        }

        return AgentRunResult(taskCompleted, runId, progressEvents, result, gifUrl)
    }

    /**
     * Stream agent execution events in real-time
     *
     * @return Iterator over AgentEvent objects (progress, completion, or failure events)
     */
    inline fun <reified T : Any> streamRunAgent(
        sessionId: String,
        runPrompt: String,
    ): Iterator<AgentEvent> {
        val request = runAgentRequest {
            this.sessionId = sessionId
            this.runPrompt = runPrompt
            if (!isUnit<T>() && !isStringType<T>()) {
                this.resultJsonSchema = toJsonSchema(T::class).toStruct()
            }
        }
        return client.streamRunAgent(request)
    }

    fun stopAgent(sessionId: String) {
        val request = stopAgentRequest { this.sessionId = sessionId }
        client.stopAgent(request).status.requireSuccess("Failed to stop agent")
    }

    data class SensitiveDataCredentials(val url: String, val credentials: Map<String, String>)

    data class AgentOptions(
        val modelProvider: ModelProvider = ModelProvider.MODEL_PROVIDER_GROQ,
        val modelName: String = ModelNames.Groq.Chat.LLAMA_4_MAVERICK,
        val initialUrl: String? = null,
        val extendSystemPrompt: String? = null,
        val overrideSystemPrompt: String? = null,
        val extendStepPrompt: String? = null,
        val includeAssets: Boolean = true,
        val headlessMode: Boolean = true,
        val recordSession: Boolean = false,
        val maxRunSteps: Int = 3,
    )

    data class AgentRunResult<T>(
        val taskCompleted: Boolean,
        val runId: String,
        val progressEvents: List<AgentEvent.AgentRunStepCompleted>,
        val result: T?,
        val gifUrl: String? = null,
    )
}

fun singleCredentials(url: String, credentials: Map<String, String>) =
    listOf(BrowserAgentService.SensitiveDataCredentials(url = url, credentials = credentials))

/** Extension function to get strongly-typed results from AgentRunCompleted events */
inline fun <reified T : Any> AgentEvent.AgentRunCompleted.getTypedResult(): T? {
    return when {
        isUnit<T>() -> Unit as T
        isStringType<T>() -> {
            if (hasResponseText()) {
                responseText as T
            } else if (hasResponseJson()) {
                responseJson.toString() as T
            } else {
                null
            }
        }
        hasResponseJson() -> {
            responseJson.toType(T::class)
        }
        else -> null
    }
}
