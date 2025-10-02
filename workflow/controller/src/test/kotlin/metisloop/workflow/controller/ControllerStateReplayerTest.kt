package metisloop.workflow.controller

import com.google.protobuf.Timestamp
import java.time.OffsetDateTime
import metisloop.shared.lib.ext.asProtoTimestamp
import metisloop.shared.lib.ext.pack
import metisloop.workflow.domain.lifecycleEvent
import metisloop.workflow.domain.nodeCompleted
import metisloop.workflow.domain.nodeFailed
import metisloop.workflow.domain.nodeInputReceived
import metisloop.workflow.domain.nodeInputRequested
import metisloop.workflow.domain.nodeStarted
import metisloop.workflow.runtime.createDomain
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import test.metisloop.workflow.flows.TestAggregate
import test.metisloop.workflow.flows.TestEvent
import test.metisloop.workflow.flows.TestEventKt.inputReceived
import test.metisloop.workflow.flows.TestEventKt.inputRequested
import test.metisloop.workflow.flows.TestEventKt.workflowInitialized
import test.metisloop.workflow.flows.TestInput
import test.metisloop.workflow.flows.testEvent

class ControllerStateReplayerTest {

    private lateinit var state: ControllerState<TestAggregate>
    private lateinit var context: ControllerContext<TestInput, TestAggregate, TestEvent>
    private lateinit var replayer: ControllerStateReplayer<TestInput, TestAggregate, TestEvent>
    private val domain = createDomain()

    private val flowId = "test-flow-123"
    private val runId = "test-run-456"
    private val flowName = "test-workflow"
    private val eventAddress = "test.event.address"

    @BeforeEach
    fun setup() {
        state = ControllerState()
        context =
            ControllerContext(
                flowId = flowId,
                runId = runId,
                flowName = flowName,
                controllerAddress = "workflow.controller.$runId",
                eventAddress = eventAddress,
                domain = domain,
                enableStateRecovery = true,
            )
        replayer = ControllerStateReplayer(domain, context, state)
    }

    @Test
    fun `test replay FlowStarted creates empty aggregate`() {
        // Arrange
        val event = createControllerEvent {
            it.lifecycleEvent = lifecycleEvent {
                flowStarted = metisloop.workflow.domain.flowStarted {}
            }
        }

        // Act
        replayer.replay(event)

        // Assert
        assertNotNull(state.latestAggregate, "Aggregate should be created")
        assertEquals(0, state.latestAggregate!!.counter, "Counter should be 0 in empty aggregate")
        assertEquals("", state.latestAggregate!!.userName, "User name should be empty")
    }

    @Test
    fun `test replay NodeStarted does not affect state`() {
        // Arrange
        val event = createControllerEvent {
            it.lifecycleEvent = lifecycleEvent {
                nodeStarted = nodeStarted { nodeId = "test-node" }
            }
        }

        // Act
        replayer.replay(event)

        // Assert - NodeStarted intentionally doesn't update currentRunningNodes during replay
        assertEquals(
            0,
            state.currentRunningNodes.size,
            "Running nodes should remain empty after replay",
        )
    }

    @Test
    fun `test replay NodeCompleted adds to terminal done set`() {
        // Arrange
        val nodeId = "completed-node"
        val event = createControllerEvent {
            it.lifecycleEvent = lifecycleEvent {
                nodeCompleted = nodeCompleted {
                    this.nodeId = nodeId
                    this.stepNumber = 1
                }
            }
        }

        // Act
        replayer.replay(event)

        // Assert
        assertTrue(state.terminalDone.contains(nodeId), "Node should be in terminal done set")
        assertEquals(1, state.terminalDone.size, "Should have exactly one terminal node")
    }

    @Test
    fun `test replay NodeFailed does not crash`() {
        // Arrange
        val event = createControllerEvent {
            it.lifecycleEvent = lifecycleEvent {
                nodeFailed = nodeFailed {
                    nodeId = "failed-node"
                    stepNumber = 1
                    errorMessage = "Test error"
                }
            }
        }

        // Act & Assert - should not throw
        replayer.replay(event)
    }

    @Test
    fun `test replay FlowCancelled sets cancellation state`() {
        // Arrange
        val reason = "User requested cancellation"
        val event = createControllerEvent {
            it.lifecycleEvent = lifecycleEvent {
                flowCancelled =
                    metisloop.workflow.domain.flowCancelled {
                        this.stepNumber = 5
                        this.reason = reason
                        this.forced = true
                        this.cancelledNodeId = "some-node"
                    }
            }
        }

        // Act
        replayer.replay(event)

        // Assert
        assertTrue(state.cancelled, "State should be marked as cancelled")
        assertEquals(reason, state.cancellationReason, "Cancellation reason should match")
    }

    @Test
    fun `test replay NodeInputRequested adds to pending inputs and applies flow events`() {
        // Arrange
        val nodeId = "input-node"
        val inputId = "input-123"
        val userName = "TestUser"

        // Create flow event to be included in the input request
        val flowEvent = testEvent { workflowInitialized = workflowInitialized { name = userName } }

        val event = createControllerEvent {
            it.lifecycleEvent = lifecycleEvent {
                nodeInputRequested = nodeInputRequested {
                    this.nodeId = nodeId
                    this.inputId = inputId
                    this.flowEvents.add(flowEvent.pack())
                }
            }
        }

        // Act
        replayer.replay(event)

        // Assert - Pending input is tracked
        assertTrue(
            state.pendingInputEvents.containsKey(inputId),
            "Input ID should be in pending inputs",
        )
        assertEquals(
            context.inputNodeAddress(nodeId),
            state.pendingInputEvents[inputId],
            "Pending input should map to correct node address",
        )
        assertEquals(1, state.pendingInputEvents.size, "Should have exactly one pending input")

        // Assert - Flow event was applied to aggregate
        assertNotNull(state.latestAggregate, "Aggregate should be updated")
        assertEquals(
            userName,
            state.latestAggregate!!.userName,
            "User name should be updated from flow event",
        )
    }

    @Test
    fun `test replay NodeInputReceived removes from pending inputs`() {
        // Arrange - First add a pending input
        val nodeId = "input-node"
        val inputId = "input-456"

        state.pendingInputEvents[inputId] = context.inputNodeAddress(nodeId)
        assertEquals(1, state.pendingInputEvents.size, "Should start with one pending input")

        val event = createControllerEvent {
            it.lifecycleEvent = lifecycleEvent {
                nodeInputReceived = nodeInputReceived {
                    this.nodeId = nodeId
                    this.inputId = inputId
                    this.inputReceived =
                        testEvent { inputReceived = inputReceived { response = "test response" } }
                            .pack()
                }
            }
        }

        // Act
        replayer.replay(event)

        // Assert
        assertFalse(
            state.pendingInputEvents.containsKey(inputId),
            "Input ID should be removed from pending inputs",
        )
        assertEquals(0, state.pendingInputEvents.size, "Pending inputs should be empty")
    }

    @Test
    fun `test replay FlowEvent applies event to aggregate`() {
        // Arrange
        val userName = "FlowEventUser"
        val flowEvent = testEvent { workflowInitialized = workflowInitialized { name = userName } }

        val event = createControllerEvent { it.flowEvent = flowEvent.pack() }

        // Act
        replayer.replay(event)

        // Assert
        assertNotNull(state.latestAggregate, "Aggregate should be updated")
        assertEquals(userName, state.latestAggregate!!.userName, "User name should be updated")
    }

    @Test
    fun `test replay multiple events in sequence updates aggregate correctly`() {
        // Arrange - Sequence of events
        val events =
            listOf(
                // 1. Start flow
                createControllerEvent {
                    it.lifecycleEvent = lifecycleEvent {
                        flowStarted = metisloop.workflow.domain.flowStarted {}
                    }
                },
                // 2. Initialize with user name
                createControllerEvent {
                    it.flowEvent =
                        testEvent {
                                workflowInitialized = workflowInitialized { name = "InitialUser" }
                            }
                            .pack()
                },
                // 3. Request input (includes input requested event)
                createControllerEvent {
                    it.lifecycleEvent = lifecycleEvent {
                        nodeInputRequested = nodeInputRequested {
                            nodeId = "input-node"
                            inputId = "input-789"
                            flowEvents.add(
                                testEvent {
                                        inputRequested = inputRequested {
                                            prompt = "Enter something"
                                        }
                                    }
                                    .pack()
                            )
                        }
                    }
                },
                // 4. Receive input response
                createControllerEvent {
                    it.lifecycleEvent = lifecycleEvent {
                        nodeInputReceived = nodeInputReceived {
                            nodeId = "input-node"
                            inputId = "input-789"
                            inputReceived =
                                testEvent {
                                        inputReceived = inputReceived { response = "User response" }
                                    }
                                    .pack()
                        }
                    }
                },
                // 5. Apply input received as flow event
                createControllerEvent {
                    it.flowEvent =
                        testEvent { inputReceived = inputReceived { response = "User response" } }
                            .pack()
                },
                // 6. Complete a node
                createControllerEvent {
                    it.lifecycleEvent = lifecycleEvent {
                        nodeCompleted = nodeCompleted {
                            nodeId = "final-node"
                            stepNumber = 3
                        }
                    }
                },
            )

        // Act - Replay all events
        events.forEach { replayer.replay(it) }

        // Assert - Aggregate state
        assertNotNull(state.latestAggregate, "Aggregate should exist")
        assertEquals("InitialUser", state.latestAggregate!!.userName, "User name should be set")
        assertTrue(state.latestAggregate!!.inputReceived, "Input received flag should be true")
        assertEquals(
            "User response",
            state.latestAggregate!!.userResponse,
            "User response should be captured",
        )

        // Assert - Pending inputs (should be empty after receiving input)
        assertEquals(
            0,
            state.pendingInputEvents.size,
            "No pending inputs should remain after receiving response",
        )

        // Assert - Terminal nodes
        assertTrue(
            state.terminalDone.contains("final-node"),
            "Final node should be in terminal done set",
        )
    }

    @Test
    fun `test replay multiple pending inputs are tracked correctly`() {
        // Arrange - Multiple input requests
        val input1Id = "input-1"
        val input2Id = "input-2"
        val input3Id = "input-3"

        val events =
            listOf(
                createControllerEvent {
                    it.lifecycleEvent = lifecycleEvent {
                        nodeInputRequested = nodeInputRequested {
                            nodeId = "node-1"
                            inputId = input1Id
                        }
                    }
                },
                createControllerEvent {
                    it.lifecycleEvent = lifecycleEvent {
                        nodeInputRequested = nodeInputRequested {
                            nodeId = "node-2"
                            inputId = input2Id
                        }
                    }
                },
                createControllerEvent {
                    it.lifecycleEvent = lifecycleEvent {
                        nodeInputRequested = nodeInputRequested {
                            nodeId = "node-3"
                            inputId = input3Id
                        }
                    }
                },
            )

        // Act
        events.forEach { replayer.replay(it) }

        // Assert
        assertEquals(3, state.pendingInputEvents.size, "Should have 3 pending inputs")
        assertTrue(state.pendingInputEvents.containsKey(input1Id), "Should contain input 1")
        assertTrue(state.pendingInputEvents.containsKey(input2Id), "Should contain input 2")
        assertTrue(state.pendingInputEvents.containsKey(input3Id), "Should contain input 3")

        assertEquals(context.inputNodeAddress("node-1"), state.pendingInputEvents[input1Id])
        assertEquals(context.inputNodeAddress("node-2"), state.pendingInputEvents[input2Id])
        assertEquals(context.inputNodeAddress("node-3"), state.pendingInputEvents[input3Id])

        // Act - Receive one of the inputs
        replayer.replay(
            createControllerEvent {
                it.lifecycleEvent = lifecycleEvent {
                    nodeInputReceived = nodeInputReceived {
                        nodeId = "node-2"
                        inputId = input2Id
                        inputReceived = testEvent {}.pack()
                    }
                }
            }
        )

        // Assert - Only that input is removed
        assertEquals(2, state.pendingInputEvents.size, "Should have 2 pending inputs remaining")
        assertTrue(state.pendingInputEvents.containsKey(input1Id), "Should still contain input 1")
        assertFalse(state.pendingInputEvents.containsKey(input2Id), "Should not contain input 2")
        assertTrue(state.pendingInputEvents.containsKey(input3Id), "Should still contain input 3")
    }

    @Test
    fun `test replay preserves aggregate through multiple flow events`() {
        // Arrange
        val event1 = createControllerEvent {
            it.flowEvent =
                testEvent { workflowInitialized = workflowInitialized { name = "Alice" } }.pack()
        }

        val event2 = createControllerEvent {
            it.flowEvent =
                testEvent { inputRequested = inputRequested { prompt = "Enter data" } }.pack()
        }

        val event3 = createControllerEvent {
            it.flowEvent =
                testEvent { inputReceived = inputReceived { response = "Alice's response" } }.pack()
        }

        // Act
        replayer.replay(event1)
        val afterEvent1 = state.latestAggregate

        replayer.replay(event2)
        val afterEvent2 = state.latestAggregate

        replayer.replay(event3)
        val afterEvent3 = state.latestAggregate

        // Assert - Each event builds on previous state
        assertEquals("Alice", afterEvent1!!.userName, "User name should be set after event 1")
        assertFalse(afterEvent1.inputRequested, "Input not requested yet after event 1")

        assertEquals("Alice", afterEvent2!!.userName, "User name should be preserved after event 2")
        assertTrue(afterEvent2.inputRequested, "Input should be requested after event 2")

        assertEquals("Alice", afterEvent3!!.userName, "User name should be preserved after event 3")
        assertTrue(afterEvent3.inputReceived, "Input should be received after event 3")
        assertEquals(
            "Alice's response",
            afterEvent3.userResponse,
            "Response should be captured after event 3",
        )
    }

    @Test
    fun `test replay with null aggregate starts with empty aggregate`() {
        // Arrange
        assertNull(state.latestAggregate, "Aggregate should start as null")

        val event = createControllerEvent {
            it.flowEvent =
                testEvent { workflowInitialized = workflowInitialized { name = "Bob" } }.pack()
        }

        // Act
        replayer.replay(event)

        // Assert
        assertNotNull(state.latestAggregate, "Aggregate should be created")
        assertEquals("Bob", state.latestAggregate!!.userName, "User name should be set")
    }

    private fun createControllerEvent(
        timestamp: Timestamp = OffsetDateTime.now().asProtoTimestamp(),
        sequenceNum: Int = 1,
        enrich: (ControllerEvent.Builder) -> Unit,
    ): ControllerEvent {
        val builder =
            ControllerEvent.newBuilder()
                .setFlowName(flowName)
                .setFlowId(flowId)
                .setRunId(runId)
                .setSequenceNumber(sequenceNum)
                .setTimestamp(timestamp)
        enrich(builder)
        return builder.build()
    }
}
