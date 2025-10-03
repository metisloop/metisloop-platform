package metisloop.services.model.app.api.builder

import com.openai.models.chat.completions.ChatCompletion
import com.openai.models.chat.completions.ChatCompletionCreateParams
import io.vertx.core.json.JsonArray
import io.vertx.core.json.JsonObject

/** Builds reinforcement message to help the model correct formatting errors. */
fun buildReinforcementMessage(error: Exception): String {
    return """
        |CRITICAL ERROR CORRECTION REQUIRED:
        |
        |Your previous response failed to parse with the following error:
        |${error.message}
        |
        |You MUST correct this error. Review the schema requirements carefully and ensure your response:
        |1. Contains ONLY valid JSON (no text before or after the JSON)
        |2. Matches the exact structure specified in the schema
        |3. Uses correct data types for all fields (objects must be objects, not strings)
        |4. Includes all required fields
        |
        |This is attempt to correct the error. Output valid JSON only.
    """
        .trimMargin()
}

/** Converts ChatCompletionCreateParams to a JSON representation for database storage. */
fun ChatCompletionCreateParams.toRequestJson(): JsonObject {
    val messages =
        JsonArray().apply {
            this@toRequestJson.messages().forEach { message ->
                add(
                    JsonObject().apply {
                        put(
                            "role",
                            when {
                                message.isSystem() -> "system"
                                message.isUser() -> "user"
                                else -> "unknown"
                            },
                        )
                        put(
                            "content",
                            when {
                                message.isSystem() -> message.system().get().content().text().get()
                                message.isUser() -> message.user().get().content().text().get()
                                else -> message.toString()
                            },
                        )
                    }
                )
            }
        }
    return JsonObject().put("messages", messages)
}

/** Converts ChatCompletion to a JSON representation for database storage. */
fun ChatCompletion.toResponseJson(): JsonObject {
    val choices =
        JsonArray().apply {
            this@toResponseJson.choices().forEach { choice ->
                add(
                    JsonObject()
                        .put("index", choice.index())
                        .put("content", choice.message().content().orElse(""))
                )
            }
        }
    return JsonObject().put("choices", choices)
}
