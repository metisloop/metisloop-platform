package metisloop.services.browseruse.api.client

import metisloop.services.browseruse.api.RunAgentResponse.StepHistory
import metisloop.services.browseruse.api.SensitiveCredentialsKt
import metisloop.services.browseruse.api.runAgentRequest
import metisloop.services.browseruse.api.sensitiveCredentials
import metisloop.services.browseruse.api.startAgentRequest
import metisloop.services.browseruse.api.stopAgentRequest
import metisloop.shared.lib.ModelNames
import metisloop.shared.lib.ext.isStringType
import metisloop.shared.lib.ext.isUnit
import metisloop.shared.lib.ext.requireSuccess
import metisloop.shared.lib.ext.toJsonSchema
import metisloop.shared.lib.ext.toStruct
import metisloop.shared.lib.ext.toType
import metisloop.shared.proto.ModelVendor

class BrowserUseService(
    val client: BrowserUseServiceClient,
    val defaultAgentOptions: AgentOptions = AgentOptions(),
) {

    fun startAgent(
        agentOptions: AgentOptions = defaultAgentOptions,
        sensitiveCredentials: List<SensitiveDataCredentials>? = null,
    ): String {
        val request = startAgentRequest {
            this.modelVendor = agentOptions.modelVendor
            this.modelName = agentOptions.modelName
            this.includeAssets = agentOptions.includeAssets
            this.headlessMode = agentOptions.headlessMode
            this.recordSession = agentOptions.recordSession
            this.maxRunSteps = agentOptions.maxRunSteps
            agentOptions.extendSystemPrompt?.let { this.extendSystemPrompt = it }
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
        val request = runAgentRequest {
            this.sessionId = sessionId
            this.runPrompt = runPrompt
            if (!isUnit<T>() && !isStringType<T>()) {
                this.resultJsonSchema = toJsonSchema(T::class).toStruct()
            }
        }
        val response = client.runAgent(request)

        response.status.requireSuccess("Failed to run agent")

        val taskCompleted = response.result.taskCompleted
        val runId = response.runId
        val stepHistory = response.stepHistory
        val result =
            if (isUnit<T>()) {
                Unit as T
            } else if (isStringType<T>()) {
                if (response.result.hasTextResponse()) {
                    response.result.textResponse as T
                } else if (response.result.hasJsonResponse()) {
                    response.result.jsonResponse.toString() as T
                } else {
                    null
                }
            } else if (response.result.hasJsonResponse()) {
                response.result.jsonResponse.toType(T::class)
            } else {
                null
            }
        return AgentRunResult(taskCompleted, runId, stepHistory, result)
    }

    fun stopAgent(sessionId: String) {
        val request = stopAgentRequest { this.sessionId = sessionId }
        client.stopAgent(request).status.requireSuccess("Failed to stop agent")
    }

    data class SensitiveDataCredentials(val url: String, val credentials: Map<String, String>)

    data class AgentOptions(
        val modelVendor: ModelVendor = ModelVendor.MODEL_VENDOR_GROQ,
        val modelName: String = ModelNames.Groq.Chat.LLAMA_4_MAVERICK,
        val initialUrl: String? = null,
        val extendSystemPrompt: String? = null,
        val includeAssets: Boolean = true,
        val headlessMode: Boolean = true,
        val recordSession: Boolean = false,
        val maxRunSteps: Int = 3,
    )

    data class AgentRunResult<T>(
        val taskCompleted: Boolean,
        val runId: String,
        val stepHistory: StepHistory,
        val result: T?,
    )
}

fun singleCredentials(url: String, credentials: Map<String, String>) =
    listOf(BrowserUseService.SensitiveDataCredentials(url = url, credentials = credentials))
