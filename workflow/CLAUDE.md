# Workflow Framework Guide

This guide provides detailed instructions for creating and managing workflow flows in the Metisloop platform.

## Workflow Architecture Overview

The workflow framework provides graph-based orchestration for complex business processes:

```
workflow/
├── controller/     # Central orchestration engine
├── domain/         # Node implementations and lifecycle management  
├── graph/          # Graph structure and routing logic
└── flows/          # Domain-specific workflow implementations
    ├── shared/     # Common flow utilities and patterns
    └── {flow-name}-v1/  # Versioned flow implementations
```

### Key Components

- **WorkflowController**: Central orchestration engine that manages workflow execution
- **WorkflowDomain**: Base class for domain-specific workflow implementations
- **Graph**: Defines workflow structure with nodes and connections
- **Nodes**: Individual execution units (Start, Step, Prompt, Decision, etc.)
- **Flows**: Complete workflow implementations with input/output definitions

## Creating a New Workflow Flow - Step by Step

### Step 1: Flow Module Structure

Create a new versioned flow module:

```
workflow/flows/{flow-name}-v1/
├── src/main/kotlin/metisloop/workflows/flows/{flowname}/
│   ├── {FlowName}Domain.kt
│   ├── {FlowName}Nodes.kt (if custom nodes needed)
│   └── {FlowName}Utils.kt (if utilities needed)
├── src/main/proto/metisloop/workflows/flows/{flowname}/
│   ├── input.proto
│   ├── output.proto (if needed)
│   └── messages.proto (if custom messages needed)
└── build.gradle.kts
```

### Step 2: Input Proto Definition

Create `src/main/proto/metisloop/workflows/flows/{flowname}/input.proto`:

```protobuf
syntax = "proto3";

package metisloop.workflows.flows.{flowname};

import "google/protobuf/timestamp.proto";
import "metisloop/shared/proto/types.proto";

option java_multiple_files = true;

// Main input message for the workflow
message {FlowName}Input {
  string request_id = 1;                    // Unique request identifier
  string persona_id = 2;                    // Persona to use for execution
  
  // Flow-specific inputs
  string target_url = 3;                    // Example: URL to process
  repeated string objectives = 4;           // Example: Goals to achieve
  {FlowName}Config config = 5;             // Configuration options
}

// Configuration for the workflow
message {FlowName}Config {
  int32 max_steps = 1;                     // Maximum number of steps to execute
  int32 timeout_seconds = 2;               // Timeout for the entire workflow
  bool debug_mode = 3;                     // Enable detailed logging
  
  // Flow-specific configuration
  bool enable_screenshots = 10;
  bool enable_html_snapshots = 11;
}

// Context passed between nodes during execution
message {FlowName}Context {
  string current_url = 1;                  // Current page URL
  string current_state = 2;                // Description of current state
  repeated {FlowName}Step completed_steps = 3;  // Steps completed so far
  map<string, string> variables = 4;       // Dynamic variables
}

// Individual step in the workflow
message {FlowName}Step {
  string step_id = 1;                      // Unique step identifier
  string description = 2;                  // What this step does
  string action_type = 3;                  // Type of action (click, type, navigate, etc.)
  string selector = 4;                     // CSS selector or element identifier
  string value = 5;                        // Value to input (for type actions)
  bool successful = 6;                     // Whether step succeeded
  string error_message = 7;                // Error details if failed
  google.protobuf.Timestamp executed_at = 8;  // When step was executed
}
```

### Step 3: Domain Implementation

Create `src/main/kotlin/metisloop/workflows/flows/{flowname}/{FlowName}Domain.kt`:

```kotlin
package metisloop.workflows.flows.{flowname}

import metisloop.workflow.domain.Domain
import metisloop.workflow.domain.WorkflowDomain
import metisloop.workflow.domain.node.PromptNodeData
import metisloop.workflow.domain.node.StartNodeData
import metisloop.workflow.domain.node.StepNodeData
import metisloop.workflow.graph.ExecutionGraph
import metisloop.workflow.graph.GraphBuilder
import metisloop.workflow.graph.NodeId
import metisloop.workflows.flows.{flowname}.{FlowName}Input

class {FlowName}Domain : WorkflowDomain<{FlowName}Input>() {

    override fun domainName(): String = "{flowname}"

    override fun buildGraph(input: {FlowName}Input): ExecutionGraph {
        return GraphBuilder()
            .startNode(NodeId("start")) {
                StartNodeData(
                    description = "Initialize {flow-name} workflow",
                    initialContext = createInitialContext(input)
                )
            }
            .stepNode(NodeId("validate-input")) {
                StepNodeData(
                    description = "Validate workflow input parameters",
                    action = "validate",
                    nextNodeIds = setOf(NodeId("setup-browser"))
                )
            }
            .stepNode(NodeId("setup-browser")) {
                StepNodeData(
                    description = "Initialize browser and navigate to target URL",
                    action = "navigate",
                    nextNodeIds = setOf(NodeId("analyze-page"))
                )
            }
            .stepNode(NodeId("analyze-page")) {
                StepNodeData(
                    description = "Analyze current page structure and content",
                    action = "analyze",
                    nextNodeIds = setOf(NodeId("determine-next-action"))
                )
            }
            .promptNode(NodeId("determine-next-action")) {
                PromptNodeData(
                    description = "Determine the next action to take",
                    promptTemplate = buildPromptTemplate(),
                    nextNodeIds = setOf(
                        NodeId("execute-action"),
                        NodeId("complete-workflow")
                    )
                )
            }
            .stepNode(NodeId("execute-action")) {
                StepNodeData(
                    description = "Execute the determined action",
                    action = "execute",
                    nextNodeIds = setOf(NodeId("verify-result"))
                )
            }
            .stepNode(NodeId("verify-result")) {
                StepNodeData(
                    description = "Verify the action was successful",
                    action = "verify",
                    nextNodeIds = setOf(
                        NodeId("determine-next-action"), // Loop back for next action
                        NodeId("complete-workflow")       // Or finish if done
                    )
                )
            }
            .stepNode(NodeId("complete-workflow")) {
                StepNodeData(
                    description = "Complete workflow and generate results",
                    action = "complete",
                    nextNodeIds = emptySet() // Terminal node
                )
            }
            .build()
    }

    private fun createInitialContext(input: {FlowName}Input): Map<String, Any> {
        return mapOf(
            "request_id" to input.requestId,
            "persona_id" to input.personaId,
            "target_url" to input.targetUrl,
            "objectives" to input.objectivesList,
            "config" to mapOf(
                "max_steps" to input.config.maxSteps,
                "timeout_seconds" to input.config.timeoutSeconds,
                "debug_mode" to input.config.debugMode,
                "enable_screenshots" to input.config.enableScreenshots,
                "enable_html_snapshots" to input.config.enableHtmlSnapshots
            ),
            "step_count" to 0,
            "completed_objectives" to emptyList<String>(),
            "current_url" to input.targetUrl,
            "current_state" to "starting"
        )
    }

    private fun buildPromptTemplate(): String {
        return """
        You are executing a {flow-name} workflow with the following context:
        
        Current URL: {{current_url}}
        Current State: {{current_state}}
        Objectives: {{objectives}}
        Steps Completed: {{step_count}}
        
        Completed Steps:
        {{#each completed_steps}}
        - {{description}}: {{#if successful}}✓{{else}}✗ ({{error_message}}){{/if}}
        {{/each}}
        
        Available Actions:
        1. NAVIGATE - Navigate to a different URL
        2. CLICK - Click on an element
        3. TYPE - Type text into an input field
        4. WAIT - Wait for an element to appear
        5. COMPLETE - Mark workflow as complete
        
        Based on the current state and objectives, what should the next action be?
        
        Respond with a JSON object containing:
        {
          "action": "NAVIGATE|CLICK|TYPE|WAIT|COMPLETE",
          "target": "CSS selector or URL",
          "value": "text to type (if applicable)",
          "reasoning": "why this action was chosen",
          "next_node": "execute-action|complete-workflow"
        }
        """.trimIndent()
    }

    override fun processNodeResult(nodeId: NodeId, result: Any, context: Map<String, Any>): Map<String, Any> {
        val updatedContext = context.toMutableMap()

        when (nodeId.value) {
            "validate-input" -> {
                updatedContext["validation_result"] = result
                updatedContext["current_state"] = "input validated"
            }
            "setup-browser" -> {
                updatedContext["browser_initialized"] = true
                updatedContext["current_state"] = "browser ready"
            }
            "analyze-page" -> {
                updatedContext["page_analysis"] = result
                updatedContext["current_state"] = "page analyzed"
            }
            "determine-next-action" -> {
                val promptResult = result as? Map<String, Any>
                promptResult?.let {
                    updatedContext["next_action"] = it["action"]
                    updatedContext["action_target"] = it["target"]
                    updatedContext["action_value"] = it["value"]
                    updatedContext["action_reasoning"] = it["reasoning"]
                }
            }
            "execute-action" -> {
                val stepResult = result as? Map<String, Any>
                stepResult?.let {
                    // Increment step count
                    val currentSteps = (updatedContext["step_count"] as? Int) ?: 0
                    updatedContext["step_count"] = currentSteps + 1
                    
                    // Update current state
                    updatedContext["current_state"] = it["new_state"] ?: "action executed"
                    updatedContext["current_url"] = it["current_url"] ?: updatedContext["current_url"]
                    
                    // Add to completed steps
                    val completedSteps = (updatedContext["completed_steps"] as? List<Map<String, Any>>) ?: emptyList()
                    val newStep = mapOf(
                        "description" to (it["description"] ?: "Unknown action"),
                        "successful" to (it["successful"] ?: false),
                        "error_message" to (it["error_message"] ?: "")
                    )
                    updatedContext["completed_steps"] = completedSteps + newStep
                }
            }
            "verify-result" -> {
                val verificationResult = result as? Map<String, Any>
                verificationResult?.let {
                    updatedContext["last_verification"] = it
                    val isObjectiveComplete = it["objective_completed"] as? Boolean ?: false
                    if (isObjectiveComplete) {
                        val completedObjectives = (updatedContext["completed_objectives"] as? List<String>) ?: emptyList()
                        val newObjective = it["completed_objective"] as? String
                        if (newObjective != null) {
                            updatedContext["completed_objectives"] = completedObjectives + newObjective
                        }
                    }
                }
            }
            "complete-workflow" -> {
                updatedContext["workflow_completed"] = true
                updatedContext["current_state"] = "completed"
                updatedContext["completion_time"] = System.currentTimeMillis()
            }
        }

        return updatedContext
    }

    override fun shouldTerminate(nodeId: NodeId, context: Map<String, Any>): Boolean {
        // Check if workflow is explicitly completed
        if (context["workflow_completed"] == true) {
            return true
        }

        // Check if maximum steps reached
        val maxSteps = ((context["config"] as? Map<String, Any>)?.get("max_steps") as? Int) ?: 100
        val currentSteps = (context["step_count"] as? Int) ?: 0
        if (currentSteps >= maxSteps) {
            return true
        }

        // Check if all objectives are completed
        val totalObjectives = (context["objectives"] as? List<String>)?.size ?: 0
        val completedObjectives = (context["completed_objectives"] as? List<String>)?.size ?: 0
        if (totalObjectives > 0 && completedObjectives >= totalObjectives) {
            return true
        }

        return false
    }

    override fun getNextNodeId(nodeId: NodeId, context: Map<String, Any>): NodeId? {
        return when (nodeId.value) {
            "start" -> NodeId("validate-input")
            "validate-input" -> {
                val validationResult = context["validation_result"] as? Map<String, Any>
                if (validationResult?.get("valid") == true) {
                    NodeId("setup-browser")
                } else {
                    NodeId("complete-workflow") // Terminate on validation failure
                }
            }
            "setup-browser" -> NodeId("analyze-page")
            "analyze-page" -> NodeId("determine-next-action")
            "determine-next-action" -> {
                val promptResult = context["next_action"] as? String
                when (promptResult) {
                    "COMPLETE" -> NodeId("complete-workflow")
                    else -> NodeId("execute-action")
                }
            }
            "execute-action" -> NodeId("verify-result")
            "verify-result" -> {
                val verificationResult = context["last_verification"] as? Map<String, Any>
                val shouldContinue = verificationResult?.get("continue_workflow") as? Boolean ?: true
                if (shouldContinue && !shouldTerminate(nodeId, context)) {
                    NodeId("determine-next-action") // Continue the loop
                } else {
                    NodeId("complete-workflow")     // Finish workflow
                }
            }
            "complete-workflow" -> null // Terminal node
            else -> null
        }
    }
}

// Register the domain
fun createDomain(): Domain = {FlowName}Domain()
```

### Step 4: Custom Nodes (If Needed)

Create `src/main/kotlin/metisloop/workflows/flows/{flowname}/{FlowName}Nodes.kt`:

```kotlin
package metisloop.workflows.flows.{flowname}

import metisloop.workflow.domain.node.NodeData
import metisloop.workflow.graph.NodeId

// Custom node data classes for flow-specific operations
data class BrowserActionNodeData(
    val description: String,
    val actionType: String,           // NAVIGATE, CLICK, TYPE, WAIT
    val selector: String? = null,     // CSS selector for element
    val value: String? = null,        // Value to input
    val waitCondition: String? = null, // Condition to wait for
    val timeoutMs: Long = 30000,      // Timeout in milliseconds
    val nextNodeIds: Set<NodeId> = emptySet()
) : NodeData

data class VerificationNodeData(
    val description: String,
    val verificationRules: List<VerificationRule>,
    val onSuccessNodeId: NodeId,
    val onFailureNodeId: NodeId
) : NodeData

data class VerificationRule(
    val name: String,
    val selector: String? = null,     // Element to check
    val expectedText: String? = null, // Expected text content
    val expectedUrl: String? = null,  // Expected URL pattern
    val condition: String             // CSS_EXISTS, TEXT_CONTAINS, URL_MATCHES, etc.
)

// Custom decision node for complex routing
data class ObjectiveDecisionNodeData(
    val description: String,
    val objectiveChecks: List<ObjectiveCheck>,
    val defaultNextNodeId: NodeId
) : NodeData

data class ObjectiveCheck(
    val objectiveName: String,
    val condition: String,           // COMPLETED, IN_PROGRESS, FAILED
    val nextNodeId: NodeId
)
```

### Step 5: Build Configuration

Create `build.gradle.kts`:

```kotlin
plugins {
    id("metisloop.enable-protobuf")
}

dependencies {
    api(project(":shared:lib"))
    api(project(":shared:proto"))
    api(project(":workflow:domain"))
    api(project(":workflow:graph"))
    api(project(":workflow:controller"))
    
    // Add service dependencies as needed
    api(project(":services:persona:api"))
    // api(project(":services:scenario:api"))
    // api(project(":services:flow:api"))
}
```

### Step 6: Integration with Workflow Controller

#### 6.1 Update settings.gradle.kts
Add to the main `settings.gradle.kts`:

```kotlin
include(":workflow:flows:{flow-name}-v1")
```

#### 6.2 Register Domain
Update the workflow controller to register your new domain (implementation depends on controller design):

```kotlin
// In workflow controller configuration
val domains = listOf(
    "scenario-runner-v1" to metisloop.workflows.flows.scenariorunner.createDomain(),
    "{flow-name}-v1" to metisloop.workflows.flows.{flowname}.createDomain()
)
```

### Step 7: Testing and Validation

#### 7.1 Create Test Data
Create test input proto messages for your workflow:

```kotlin
val testInput = {FlowName}Input.newBuilder()
    .setRequestId("test-request-001")
    .setPersonaId("test-persona-id")
    .setTargetUrl("https://example.com/login")
    .addObjectives("Successfully log in to the application")
    .addObjectives("Navigate to user dashboard")
    .setConfig({FlowName}Config.newBuilder()
        .setMaxSteps(50)
        .setTimeoutSeconds(300)
        .setDebugMode(true)
        .setEnableScreenshots(true)
        .setEnableHtmlSnapshots(true)
        .build())
    .build()
```

#### 7.2 Add to Test Harness
Update `tests/shared/src/main/kotlin/metisloop/test/shared/TestHarness.kt` to include workflow testing:

```kotlin
// Add workflow execution method
fun executeWorkflow(domainName: String, input: Any): WorkflowResult {
    // Implementation depends on workflow controller API
    return workflowController.execute(domainName, input)
}
```

#### 7.3 Create Sandbox Test
Create `tests/sandbox/src/main/kotlin/metisloop/test/sandbox/flows/{FlowName}FlowSandbox.kt`:

```kotlin
package metisloop.test.sandbox.flows

import metisloop.test.shared.testSafely
import metisloop.workflows.flows.{flowname}.*

fun main() = testSafely {
    // Start required services
    val dbCredentials = it.startDatabase()
    it.startPersonaService(createDbConfigStore(dbCredentials))
    
    // Create test input
    val input = {FlowName}Input.newBuilder()
        .setRequestId("sandbox-test-${System.currentTimeMillis()}")
        .setPersonaId("test-persona")
        .setTargetUrl("https://httpbin.org/forms/post")
        .addObjectives("Fill out and submit the form")
        .addObjectives("Verify successful submission")
        .setConfig({FlowName}Config.newBuilder()
            .setMaxSteps(20)
            .setTimeoutSeconds(120)
            .setDebugMode(true)
            .setEnableScreenshots(true)
            .build())
        .build()
    
    println("Starting {flow-name} workflow...")
    println("Input: $input")
    
    // Execute workflow (implementation depends on controller)
    val result = it.executeWorkflow("{flow-name}-v1", input)
    
    println("Workflow completed!")
    println("Result: $result")
    println("Steps executed: ${result.stepsExecuted}")
    println("Success: ${result.successful}")
    
    if (result.successful) {
        println("All objectives completed successfully")
    } else {
        println("Workflow failed: ${result.errorMessage}")
    }
}
```

## Advanced Flow Patterns

### Conditional Branching
```kotlin
.decisionNode(NodeId("check-login-status")) {
    DecisionNodeData(
        description = "Check if user is already logged in",
        conditions = listOf(
            DecisionCondition(
                condition = "{{current_url}} contains '/dashboard'",
                nextNodeId = NodeId("navigate-to-target")
            ),
            DecisionCondition(
                condition = "{{page_analysis.login_required}} == true",
                nextNodeId = NodeId("perform-login")
            )
        ),
        defaultNextNodeId = NodeId("analyze-page")
    )
}
```

### Parallel Execution
```kotlin
.parallelNode(NodeId("gather-page-data")) {
    ParallelNodeData(
        description = "Gather multiple data points from page",
        parallelBranches = listOf(
            NodeId("extract-form-fields"),
            NodeId("capture-screenshot"),
            NodeId("save-html-snapshot")
        ),
        joinNodeId = NodeId("process-gathered-data")
    )
}
```

### Error Handling
```kotlin
.tryNode(NodeId("risky-operation")) {
    TryNodeData(
        description = "Attempt operation that might fail",
        tryNodeId = NodeId("perform-operation"),
        catchNodeId = NodeId("handle-error"),
        finallyNodeId = NodeId("cleanup")
    )
}
```

### Loop Constructs
```kotlin
.loopNode(NodeId("process-items")) {
    LoopNodeData(
        description = "Process each item in the list",
        condition = "{{remaining_items.length}} > 0",
        bodyNodeId = NodeId("process-single-item"),
        nextNodeId = NodeId("finalize-processing"),
        maxIterations = 100
    )
}
```

## Best Practices

### Domain Design
- Keep domains focused on specific business processes
- Design for reusability across similar workflows
- Use clear, descriptive node names and descriptions
- Plan for error conditions and edge cases

### Context Management
- Use structured context with consistent key names
- Validate context at key transition points
- Clean up unused context data to prevent memory leaks
- Store intermediate results for debugging and recovery

### Prompt Engineering
- Write clear, specific prompts for LLM nodes
- Include relevant context and constraints
- Provide examples of expected responses
- Handle ambiguous or malformed LLM responses gracefully

### Performance Considerations
- Set appropriate timeouts for each node type
- Use parallel execution where operations are independent
- Implement circuit breakers for external service calls
- Monitor workflow execution metrics

### Testing Strategy
- Test individual nodes in isolation where possible
- Create comprehensive end-to-end workflow tests
- Test error conditions and recovery scenarios
- Use sandbox environments for safe experimentation

### Versioning and Evolution
- Version flows with semantic versioning (v1, v2, etc.)
- Maintain backward compatibility for input/output formats
- Plan migration strategies for workflow schema changes
- Document breaking changes and upgrade paths