package metisloop.workflow.controller

import com.google.protobuf.GeneratedMessage
import java.util.concurrent.atomic.AtomicInteger

class ControllerState<AGGREGATE : GeneratedMessage> {
    var cancelled: Boolean = false
    var cancellationReason: String? = null
    var currentRunningNodes: MutableSet<String> = mutableSetOf()
    var latestAggregate: AGGREGATE? = null
    var cleanupInProgress: Boolean = false
    var completionCount: MutableMap<String, Int> = mutableMapOf()
    var terminalDone: MutableSet<String> = mutableSetOf()
    var pendingInputEvents: MutableMap<String, String> = mutableMapOf()

    val eventSequenceNumber = AtomicInteger(0)
    val nodeStepNumber = AtomicInteger(0)
}
