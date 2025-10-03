package metisloop.services.model.app.api

import com.openai.models.chat.completions.ChatCompletion
import io.vertx.core.json.JsonObject
import java.time.Duration
import java.time.OffsetDateTime
import metisloop.services.model.db.ModelCallsDao
import metisloop.services.model.db.enums.ModelCallStatus

/** Tracks model call lifecycle in the database, managing insert and update operations. */
class ModelCallTracker(
    private val modelCallsDao: ModelCallsDao,
    private val modelProvider: String,
    private val modelName: String,
) {
    private var modelCallId: Int? = null
    private var startTime: OffsetDateTime? = null

    fun startTracking(requestJson: JsonObject): Int {
        val now = OffsetDateTime.now()
        startTime = now
        modelCallId =
            modelCallsDao.insert(
                startTime = now,
                modelProvider = modelProvider,
                modelName = modelName,
                requestPrompt = requestJson.encode(),
                status = ModelCallStatus.success,
            )
        return modelCallId!!
    }

    fun recordSuccess(chatCompletion: ChatCompletion, responseJson: JsonObject) {
        val endTime = OffsetDateTime.now()
        val latencyMs = Duration.between(startTime!!, endTime).toMillis()
        val usage = chatCompletion.usage().get()

        modelCallsDao.update(
            id = modelCallId!!,
            promptTokens = usage.promptTokens().toInt(),
            completionTokens = usage.completionTokens().toInt(),
            totalTokens = usage.totalTokens().toInt(),
            endTime = endTime,
            latencyMs = latencyMs.toInt(),
            responseOutput = responseJson.encode(),
            status = ModelCallStatus.success,
        )
    }

    fun recordFailure(errorMessage: String) {
        val endTime = OffsetDateTime.now()
        val latencyMs = Duration.between(startTime!!, endTime).toMillis()

        modelCallsDao.update(
            id = modelCallId!!,
            endTime = endTime,
            latencyMs = latencyMs.toInt(),
            status = ModelCallStatus.failure,
            errorMessage = errorMessage,
        )
    }
}
