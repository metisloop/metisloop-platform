# Create a Flow
```shell
grpcurl -plaintext \
-d '{"flow_name": "myFlow", "input": {"type_url": "example.Type", "value": "Cg..."}}' \
localhost:8085 metisloop.services.flow.api.FlowService/CreateFlow
```

# Get Flow Graph
```shell
grpcurl -plaintext \
-d '{"flow_name": "myFlow"}' \
localhost:8085 metisloop.services.flow.api.FlowService/GetFlowGraph
```

# Start Flow Run
```shell
grpcurl -plaintext \
-d '{"flow_id": "flow-123"}' \
localhost:8085 metisloop.services.flow.api.FlowService/StartFlowRun
```

# Cancel Flow Run
```shell
grpcurl -plaintext \
-d '{"run_id": "run-123"}' \
localhost:8085 metisloop.services.flow.api.FlowService/CancelFlowRun
```

# Stream Flow Run (server-streaming, stays open)
```shell
grpcurl -plaintext \
-d '{"run_id": "run-123"}' \
localhost:8085 metisloop.services.flow.api.FlowService/StreamFlowRun
```

# Submit Flow Run Input
```shell
grpcurl -plaintext \
-d '{"run_id": "run-123", "input_id": "input-1", "input": {"type_url": "example.Type", "value": "Cg..."}}' \
localhost:8085 metisloop.services.flow.api.FlowService/SubmitFlowRunInput
```
