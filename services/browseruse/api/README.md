# Start agent
```shell
grpcurl -plaintext -d '{"session_id": "abc123", "task": "open wikipedia and navigate to a page about donald trump"}' localhost:50051 \
metisloop.agents.browseruse.api.AgentService/StartAgent
```


# Step agent
```shell
grpcurl -plaintext -d '{"session_id": "abc123"}' localhost:50051 \
metisloop.agents.browseruse.api.AgentService/StepAgent
```

# Stop agent
```shell
grpcurl -plaintext -d '{"session_id": "abc123"}' localhost:50051 \
metisloop.agents.browseruse.api.AgentService/StopAgent
```
