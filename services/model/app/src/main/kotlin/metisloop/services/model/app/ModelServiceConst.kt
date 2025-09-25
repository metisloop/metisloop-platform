package metisloop.services.model.app

import metisloop.shared.proto.ModelVendor

object ModelServiceConst {

    object Config {
        const val APP_CONFIG = "model_config.json"
    }

    object VerticleAddress {
        const val CHAT_GENERATION_ADDRESS_PREFIX = "chat_generation_address"
        const val IMAGE_GENERATION_ADDRESS_PREFIX = "image_generation_address"

        fun getChatGenerationAddress(vendor: ModelVendor): String =
            "${CHAT_GENERATION_ADDRESS_PREFIX}_${vendor.name.lowercase()}"

        fun getImageGenerationAddress(vendor: ModelVendor): String =
            "${IMAGE_GENERATION_ADDRESS_PREFIX}_${vendor.name.lowercase()}"
    }

    object Env {
        const val OPENAI_API_KEY = "OPENAI_API_KEY"
        const val ANTHROPIC_API_KEY = "ANTHROPIC_API_KEY"
        const val GROQ_API_KEY = "GROQ_API_KEY"
        const val MODEL_PROMPTS_BUCKET = "MODEL_PROMPTS_BUCKET"
    }

    object VendorBaseUrls {
        const val OPENAI = "https://api.openai.com/v1"
        const val ANTHROPIC = "https://api.anthropic.com/v1"
        const val GROQ = "https://api.groq.com/openai/v1"
    }
}
