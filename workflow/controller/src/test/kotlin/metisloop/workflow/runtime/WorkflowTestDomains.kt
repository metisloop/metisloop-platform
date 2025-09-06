package metisloop.workflow.runtime

import metisloop.shared.lib.ext.unpack
import metisloop.shared.proto.ProtoEnvelope
import metisloop.workflow.controller.Domain
import test.metisloop.workflow.flows.TestAggregate
import test.metisloop.workflow.flows.TestEvent
import test.metisloop.workflow.flows.TestInput
import test.metisloop.workflow.flows.testAggregate

fun createDomain(): Domain<TestInput, TestAggregate, TestEvent> =
    object : Domain<TestInput, TestAggregate, TestEvent> {

        override fun unpackAggregate(envelope: ProtoEnvelope) =
            envelope.unpack(TestAggregate.parser())

        override fun unpackEvent(envelope: ProtoEnvelope) = envelope.unpack(TestEvent.parser())

        override fun unpackInput(envelope: ProtoEnvelope) = envelope.unpack(TestInput.parser())

        override fun applyEvent(aggregate: TestAggregate, event: TestEvent): TestAggregate {
            return when {
                event.hasWorkflowInitialized() ->
                    applyWorkflowInitialized(aggregate, event.workflowInitialized)
                event.hasInputRequested() -> applyInputRequested(aggregate, event.inputRequested)
                event.hasInputReceived() -> applyInputReceived(aggregate, event.inputReceived)
                else -> aggregate
            }
        }

        private fun applyWorkflowInitialized(
            aggregate: TestAggregate,
            event: TestEvent.WorkflowInitialized,
        ): TestAggregate = aggregate.toBuilder().apply { userName = event.name }.build()

        private fun applyInputRequested(
            aggregate: TestAggregate,
            event: TestEvent.InputRequested,
        ): TestAggregate = aggregate.toBuilder().apply { inputRequested = true }.build()

        private fun applyInputReceived(
            aggregate: TestAggregate,
            event: TestEvent.InputReceived,
        ): TestAggregate =
            aggregate
                .toBuilder()
                .apply {
                    userResponse = event.response
                    inputReceived = true
                    inputRequested = false
                }
                .build()

        override fun createEmptyAggregate() = testAggregate {}
    }
