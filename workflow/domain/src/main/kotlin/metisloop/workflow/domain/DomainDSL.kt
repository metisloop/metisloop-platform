package metisloop.workflow.domain

import com.google.protobuf.GeneratedMessage
import metisloop.workflow.domain.verticle.StepNodeVerticle

inline fun <reified AGGREGATE : GeneratedMessage, reified EVENT : GeneratedMessage> lambda(
    noinline block: (AGGREGATE) -> List<EVENT>
): StepNodeVerticle<AGGREGATE, EVENT> =
    object : StepNodeVerticle<AGGREGATE, EVENT>() {
        override fun onStep(aggregate: AGGREGATE): List<EVENT> {
            return block(aggregate)
        }
    }
