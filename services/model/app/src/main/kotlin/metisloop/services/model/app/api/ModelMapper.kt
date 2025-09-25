package metisloop.services.model.app.api

import metisloop.shared.proto.ModelVendor

fun asVendorName(model: ModelVendor) =
    when (model) {
        ModelVendor.MODEL_VENDOR_OPENAI -> "openai"
        ModelVendor.MODEL_VENDOR_ANTHROPIC -> "anthropic"
        ModelVendor.MODEL_VENDOR_GROQ -> "groq"
        else -> "unknown"
    }
