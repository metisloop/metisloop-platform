package metisloop.services.model.app.api

import metisloop.shared.proto.ModelProvider

fun asProviderName(model: ModelProvider) =
    when (model) {
        ModelProvider.MODEL_PROVIDER_OPENAI -> "openai"
        ModelProvider.MODEL_PROVIDER_ANTHROPIC -> "anthropic"
        ModelProvider.MODEL_PROVIDER_GROQ -> "groq"
        else -> "unknown"
    }
