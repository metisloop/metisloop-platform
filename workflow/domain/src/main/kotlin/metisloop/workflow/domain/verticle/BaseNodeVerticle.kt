package metisloop.workflow.domain.verticle

import io.vertx.core.json.JsonObject
import java.time.OffsetDateTime
import metisloop.shared.lib.ext.asProtoTimestamp
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.workflow.domain.NodeConst
import metisloop.workflow.domain.NodeResult
import metisloop.workflow.domain.NodeResultKt.nodeError
import metisloop.workflow.domain.nodeResult

@Suppress("unused")
abstract class BaseNodeVerticle : BaseVerticle() {

    protected lateinit var nodeConfig: NodeConfig

    init {
        super.logInfo("starting $this")
    }

    override suspend fun onStarted(config: JsonObject) {
        nodeConfig = NodeConfig.from(config)
        logInfo(
            "Node ${nodeConfig.nodeId} initialised (in=${nodeConfig.inputAddress}, out=${nodeConfig.resultAddress})"
        )
    }

    final override fun resolveAddresses(config: JsonObject) = buildList {
        add(nodeConfig.inputAddress)
    }

    fun doSafely(block: () -> Unit) {
        var attempt = 0
        val maxRetries = nodeConfig.retryCount
        while (true) {
            try {
                block()
                break
            } catch (ex: Throwable) {
                if (attempt >= maxRetries) {
                    logError("failed after $maxRetries retries")
                    handleError(ex)
                    return
                }
                attempt++
                logWarn("attempt $attempt/$maxRetries failed: ${ex.message}")
            }
        }
    }

    private fun handleError(exception: Throwable) {
        val nodeResult = nodeResult {
            this.nodeId = nodeConfig.nodeId
            this.nodeResultType = NodeResult.NodeResultType.NODE_RESULT_PROCESSED
            this.error = nodeError {
                this.errorMessage =
                    exception.message ?: "Unknown error: ${exception.javaClass.simpleName}"
            }
            this.timestamp = OffsetDateTime.now().asProtoTimestamp()
        }
        publish(nodeConfig.resultAddress, nodeResult)
        logError(
            "error handled – published to ${nodeConfig.resultAddress} with error: ${exception.message}"
        )
    }

    override fun logInfo(message: String) {
        super.logInfo("[${nodeConfig.workflowId}/${nodeConfig.nodeId}] $message")
    }

    override fun logWarn(message: String) {
        super.logInfo("[${nodeConfig.workflowId}/${nodeConfig.nodeId}] $message")
    }

    override fun logError(message: String, exception: Exception?) {
        super.logError("[${nodeConfig.workflowId}/${nodeConfig.nodeId}] $message", exception)
    }

    data class NodeConfig(
        val workflowId: String,
        val nodeId: String,
        val inputAddress: String,
        val resultAddress: String,
        val retryCount: Int,
    ) {
        companion object {
            fun from(cfg: JsonObject) =
                NodeConfig(
                    workflowId =
                        cfg.getString(NodeConst.WORKFLOW_ID) ?: error("Missing 'workflowId'"),
                    nodeId = cfg.getString(NodeConst.NODE_ID) ?: error("Missing 'nodeId'"),
                    inputAddress =
                        cfg.getString(NodeConst.INPUT_ADDRESS) ?: error("Missing 'inputAddress'"),
                    resultAddress =
                        cfg.getString(NodeConst.RESULT_ADDRESS) ?: error("Missing 'resultAddress'"),
                    retryCount = cfg.getInteger(NodeConst.RETRIES) ?: 0,
                )
        }
    }
}
