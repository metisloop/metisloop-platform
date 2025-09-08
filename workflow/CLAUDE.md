# Workflow Framework Guide

## Architecture

Graph-based workflow orchestration with domain-specific implementations:

```
workflow/
├── controller/     # Orchestration engine
├── domain/         # Node implementations  
├── graph/          # Graph structure and routing
└── flows/          # Domain-specific implementations
    └── {flow-name}-v1/  # Versioned flow modules
```

## Key Components

- **WorkflowDomain**: Base class extending `WorkflowDomain<InputType>`
- **Graph**: Node structure with connections and routing logic
- **Nodes**: Start, Step, Prompt, Decision execution units
- **Context**: State passed between nodes during execution

## Creating a New Flow

### 1. Module Structure
```
workflow/flows/{flow-name}-v1/
├── src/main/kotlin/metisloop/workflows/flows/{flowname}/
│   └── {FlowName}Domain.kt
├── src/main/proto/metisloop/workflows/flows/{flowname}/
│   └── input.proto
└── build.gradle.kts
```

### 2. Input Proto
```protobuf
message {FlowName}Input {
  string request_id = 1;
  string persona_id = 2;
  string target_url = 3;
  repeated string objectives = 4;
  {FlowName}Config config = 5;
}
```

### 3. Domain Implementation
```kotlin
class {FlowName}Domain : WorkflowDomain<{FlowName}Input>() {
    override fun domainName(): String = "{flowname}"
    
    override fun buildGraph(input: {FlowName}Input): ExecutionGraph {
        return GraphBuilder()
            .startNode(NodeId("start")) { /* ... */ }
            .stepNode(NodeId("action")) { /* ... */ }
            .promptNode(NodeId("decision")) { /* ... */ }
            .build()
    }
    
    override fun processNodeResult(nodeId: NodeId, result: Any, context: Map<String, Any>): Map<String, Any>
    override fun getNextNodeId(nodeId: NodeId, context: Map<String, Any>): NodeId?
}
```

### 4. Build Configuration
```kotlin
dependencies {
    api(project(":workflow:domain"))
    api(project(":workflow:graph"))
    api(project(":shared:proto"))
}
```

### 5. Integration
- Add to `settings.gradle.kts`: `include(":workflow:flows:{flow-name}-v1")`
- Register domain with workflow controller
- Create sandbox test in `tests/sandbox/`

## Node Types

- **StartNode**: Initialize with context
- **StepNode**: Execute actions (validate, navigate, analyze)  
- **PromptNode**: LLM decision making with templates
- **DecisionNode**: Conditional branching
- **ParallelNode**: Concurrent execution

## Context Management

Pass structured data between nodes:
```kotlin
private fun createInitialContext(input: Input): Map<String, Any> {
    return mapOf(
        "request_id" to input.requestId,
        "objectives" to input.objectivesList,
        "step_count" to 0
    )
}
```

## Key Patterns

- Use `sendAndReceiveSafely` for service communication
- Implement termination conditions in `shouldTerminate()`
- Handle node routing in `getNextNodeId()`
- Version flows with `-v1`, `-v2` suffixes