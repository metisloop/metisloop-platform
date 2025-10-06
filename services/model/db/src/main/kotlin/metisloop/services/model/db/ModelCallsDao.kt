package metisloop.services.model.db

import java.time.OffsetDateTime
import metisloop.services.model.db.enums.ModelCallStatus
import metisloop.services.model.db.tables.records.ModelLlmCallsRecord
import metisloop.services.model.db.tables.references.MODEL_LLM_CALLS
import metisloop.shared.lib.db.Dao
import org.jooq.DSLContext

class ModelCallsDao(dslContext: DSLContext) : Dao(dslContext) {

    fun insert(
        startTime: OffsetDateTime,
        endTime: OffsetDateTime? = null,
        latencyMs: Int? = null,
        modelProvider: String? = null,
        modelName: String? = null,
        requestPrompt: String,
        responseOutput: String? = null,
        promptTokens: Int? = null,
        completionTokens: Int? = null,
        totalTokens: Int? = null,
        status: ModelCallStatus = ModelCallStatus.success,
        errorMessage: String? = null,
    ): Int = withTransactionReturning {
        it.insertInto(MODEL_LLM_CALLS)
            .set(MODEL_LLM_CALLS.STARTED_AT, startTime)
            .set(MODEL_LLM_CALLS.ENDED_AT, endTime)
            .set(MODEL_LLM_CALLS.LATENCY_MS, latencyMs)
            .set(MODEL_LLM_CALLS.MODEL_VENDOR, modelProvider)
            .set(MODEL_LLM_CALLS.MODEL_NAME, modelName)
            .set(MODEL_LLM_CALLS.REQUEST_PROMPT, requestPrompt)
            .set(MODEL_LLM_CALLS.RESPONSE_OUTPUT, responseOutput)
            .set(MODEL_LLM_CALLS.PROMPT_TOKENS, promptTokens)
            .set(MODEL_LLM_CALLS.COMPLETION_TOKENS, completionTokens)
            .set(MODEL_LLM_CALLS.TOTAL_TOKENS, totalTokens)
            .set(MODEL_LLM_CALLS.STATUS, status)
            .set(MODEL_LLM_CALLS.ERROR_MESSAGE, errorMessage)
            .returning(MODEL_LLM_CALLS.ID)
            .fetchOne()!!
            .id!!
    }

    fun findById(id: Int): ModelLlmCallsRecord? {
        return dslContext.selectFrom(MODEL_LLM_CALLS).where(MODEL_LLM_CALLS.ID.eq(id)).fetchOne()
    }

    fun findByStatus(status: ModelCallStatus): List<ModelLlmCallsRecord> {
        return dslContext
            .selectFrom(MODEL_LLM_CALLS)
            .where(MODEL_LLM_CALLS.STATUS.eq(status))
            .orderBy(MODEL_LLM_CALLS.CREATED_AT.desc())
            .fetch()
    }

    fun findByModelProvider(modelProvider: String): List<ModelLlmCallsRecord> {
        return dslContext
            .selectFrom(MODEL_LLM_CALLS)
            .where(MODEL_LLM_CALLS.MODEL_VENDOR.eq(modelProvider))
            .orderBy(MODEL_LLM_CALLS.CREATED_AT.desc())
            .fetch()
    }

    fun findByTimeRange(
        startTime: OffsetDateTime,
        endTime: OffsetDateTime,
    ): List<ModelLlmCallsRecord> {
        return dslContext
            .selectFrom(MODEL_LLM_CALLS)
            .where(MODEL_LLM_CALLS.STARTED_AT.between(startTime, endTime))
            .orderBy(MODEL_LLM_CALLS.STARTED_AT.desc())
            .fetch()
    }

    fun update(
        id: Int,
        endTime: OffsetDateTime? = null,
        latencyMs: Int? = null,
        responseOutput: String? = null,
        promptTokens: Int? = null,
        completionTokens: Int? = null,
        totalTokens: Int? = null,
        status: ModelCallStatus? = null,
        errorMessage: String? = null,
    ) = withTransaction { tx ->
        // We need at least one field set to avoid SQL error, so always set updated_at
        val updateQuery =
            tx.update(MODEL_LLM_CALLS).set(MODEL_LLM_CALLS.UPDATED_AT, OffsetDateTime.now())

        endTime?.let { e -> updateQuery.set(MODEL_LLM_CALLS.ENDED_AT, e) }
        latencyMs?.let { l -> updateQuery.set(MODEL_LLM_CALLS.LATENCY_MS, l) }
        responseOutput?.let { r -> updateQuery.set(MODEL_LLM_CALLS.RESPONSE_OUTPUT, r) }
        promptTokens?.let { p -> updateQuery.set(MODEL_LLM_CALLS.PROMPT_TOKENS, p) }
        completionTokens?.let { c -> updateQuery.set(MODEL_LLM_CALLS.COMPLETION_TOKENS, c) }
        totalTokens?.let { t -> updateQuery.set(MODEL_LLM_CALLS.TOTAL_TOKENS, t) }
        status?.let { s -> updateQuery.set(MODEL_LLM_CALLS.STATUS, s) }
        errorMessage?.let { e -> updateQuery.set(MODEL_LLM_CALLS.ERROR_MESSAGE, e) }

        updateQuery.where(MODEL_LLM_CALLS.ID.eq(id)).execute()
    }

    fun delete(id: Int) = withTransaction {
        it.deleteFrom(MODEL_LLM_CALLS).where(MODEL_LLM_CALLS.ID.eq(id)).execute()
    }

    fun countByStatus(status: ModelCallStatus): Int {
        return dslContext
            .selectCount()
            .from(MODEL_LLM_CALLS)
            .where(MODEL_LLM_CALLS.STATUS.eq(status))
            .fetchOne(0, Int::class.java) ?: 0
    }
}
