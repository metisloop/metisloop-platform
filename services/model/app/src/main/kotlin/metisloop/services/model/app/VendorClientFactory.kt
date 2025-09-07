package metisloop.services.model.app

import com.openai.client.OpenAIClient
import com.openai.client.okhttp.OpenAIOkHttpClient
import io.vertx.core.json.JsonObject
import metisloop.services.model.ModelServiceConst
import metisloop.services.model.ModelServiceConst.VendorBaseUrls
import metisloop.shared.proto.ModelVendor

class VendorClientFactory(private val config: JsonObject) {

    fun createClient(vendor: ModelVendor): OpenAIClient {
        return when (vendor) {
            ModelVendor.MODEL_VENDOR_OPENAI ->
                createClient(VendorBaseUrls.OPENAI, ModelServiceConst.Env.OPENAI_API_KEY)
            ModelVendor.MODEL_VENDOR_ANTHROPIC ->
                createClient(VendorBaseUrls.ANTHROPIC, ModelServiceConst.Env.ANTHROPIC_API_KEY)
            ModelVendor.MODEL_VENDOR_GROQ ->
                createClient(VendorBaseUrls.GROQ, ModelServiceConst.Env.GROQ_API_KEY)
            else -> throw IllegalArgumentException("Unsupported vendor: $vendor")
        }
    }

    private fun createClient(baseUrl: String, apiKeyEnv: String): OpenAIClient {
        val apiKey =
            config.getString(apiKeyEnv)
                ?: throw IllegalArgumentException("$apiKeyEnv not configured")
        return OpenAIOkHttpClient.builder().baseUrl(baseUrl).apiKey(apiKey).build()
    }
}
