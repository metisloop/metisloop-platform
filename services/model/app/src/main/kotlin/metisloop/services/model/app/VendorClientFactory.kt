package metisloop.services.model.app

import com.openai.client.OpenAIClient
import com.openai.client.okhttp.OpenAIOkHttpClient
import io.vertx.core.json.JsonObject
import metisloop.services.model.app.ModelServiceConst.VendorBaseUrls
import metisloop.shared.proto.ModelProvider

class ProviderClientFactory(private val config: JsonObject) {

    fun createClient(provider: ModelProvider): OpenAIClient {
        return when (provider) {
            ModelProvider.MODEL_PROVIDER_OPENAI ->
                createClient(VendorBaseUrls.OPENAI, ModelServiceConst.Env.OPENAI_API_KEY)
            ModelProvider.MODEL_PROVIDER_ANTHROPIC ->
                createClient(VendorBaseUrls.ANTHROPIC, ModelServiceConst.Env.ANTHROPIC_API_KEY)
            ModelProvider.MODEL_PROVIDER_GROQ ->
                createClient(VendorBaseUrls.GROQ, ModelServiceConst.Env.GROQ_API_KEY)
            else -> throw IllegalArgumentException("Unsupported provider: $provider")
        }
    }

    private fun createClient(baseUrl: String, apiKeyEnv: String): OpenAIClient {
        val apiKey =
            config.getString(apiKeyEnv)
                ?: throw IllegalArgumentException("$apiKeyEnv not configured")
        return OpenAIOkHttpClient.builder().baseUrl(baseUrl).apiKey(apiKey).build()
    }
}
