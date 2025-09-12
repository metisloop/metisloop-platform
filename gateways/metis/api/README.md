# Metis Gateway API

This document provides `grpcurl` commands to interact with the PersonaGateway and ScenarioGateway services running on port 8080.

## Prerequisites

Install `grpcurl` if you haven't already:
```bash
# macOS
brew install grpcurl

# Linux
go install github.com/fullstorydev/grpcurl/cmd/grpcurl@latest
```

## PersonaGateway Commands

### 1. List Personas

```bash
grpcurl -plaintext localhost:8080 metisloop.gateways.metis.api.PersonaGateway/ListPersonas
```

### 2. Create Persona

```bash
grpcurl -d '{
  "name": "John Doe", 
  "role": "developer", 
  "traits": ["TRAIT_TECH_SAVVY", "TRAIT_CURIOUS"]
}' platform-dev.metisloop.com:443 metisloop.gateways.metis.api.PersonaGateway/CreatePersona
```

### 3. Get Persona by ID

```bash
grpcurl -plaintext -d '{
  "id": "YOUR_PERSONA_ID_HERE"
}' localhost:8080 metisloop.gateways.metis.api.PersonaGateway/GetPersona
```

### 4. Delete Persona

```bash
grpcurl -plaintext -d '{
  "id": "YOUR_PERSONA_ID_HERE"
}' localhost:8080 metisloop.gateways.metis.api.PersonaGateway/DeletePersona
```

### Available Traits

- `TRAIT_UNSPECIFIED` (0)
- `TRAIT_TECH_SAVVY` (1)
- `TRAIT_NOVICE` (2)
- `TRAIT_CURIOUS` (3)

## ScenarioGateway Commands

### 1. List Scenarios

```bash
grpcurl -plaintext localhost:8080 metisloop.gateways.metis.api.ScenarioGateway/ListScenarios
```

### 2. Create Scenario

```bash
grpcurl -plaintext -d '{
  "name": "Test login flow",
  "description": "A user tries to log in with valid credentials",
  "persona_id": "4f7552cc-82e4-428c-9672-67279845d421",
  "scenario_type": "SCENARIO_TYPE_EXPLORATORY",
  "initial_url": "https://example.com/login",
  "objectives": [
    {
      "goal": "Navigate to login page",
      "expectation": "User should see login form"
    },
    {
      "goal": "Enter valid credentials and submit",
      "expectation": "User should be redirected to dashboard"
    }
  ]
}' localhost:8080 metisloop.gateways.metis.api.ScenarioGateway/CreateScenario
```

### 3. Run Scenario

```bash
grpcurl -plaintext -d '{
  "scenario_id": "c7fffcaf-446c-4f0a-9c43-554090de05d3"
}' localhost:8080 metisloop.gateways.metis.api.ScenarioGateway/RunScenario
```

### 4. List Scenario Runs

```bash
# List all scenario runs
grpcurl -plaintext localhost:8080 metisloop.gateways.metis.api.ScenarioGateway/ListScenarioRuns

# Filter by scenario ID
grpcurl -plaintext -d '{
  "filter": {
    "scenario_id": "YOUR_SCENARIO_ID_HERE"
  }
}' localhost:8080 metisloop.gateways.metis.api.ScenarioGateway/ListScenarioRuns
```

### 5. Stream Scenario Run Events

```bash
grpcurl -plaintext -d '{
  "run_id": "020e3a91-0226-4842-86e9-9402553508b6"
}' localhost:8080 metisloop.gateways.metis.api.ScenarioGateway/StreamScenarioRun
```

### Available Scenario Types

- `SCENARIO_TYPE_UNSPECIFIED` (0)
- `SCENARIO_TYPE_EXPLORATORY` (1)
- `SCENARIO_TYPE_REGRESSION` (2)

### Available Run Statuses

- `RUN_STATUS_UNSPECIFIED` (0)
- `RUN_STATUS_QUEUED` (1)
- `RUN_STATUS_IN_PROGRESS` (2)
- `RUN_STATUS_COMPLETED` (3)
- `RUN_STATUS_FAILED` (4)

## Complete Workflow Examples

### Persona Workflow

```bash
# 1. Create a new persona
grpcurl -plaintext -d '{
  "name": "Alice Smith", 
  "role": "designer", 
  "traits": ["TRAIT_CURIOUS", "TRAIT_NOVICE"]
}' localhost:8080 metisloop.gateways.metis.api.PersonaGateway/CreatePersona

# 2. List all personas to see the created persona
grpcurl -plaintext localhost:8080 metisloop.gateways.metis.api.PersonaGateway/ListPersonas

# 3. Get specific persona (replace with actual ID from create response)
grpcurl -plaintext -d '{
  "id": "replace-with-actual-id"
}' localhost:8080 metisloop.gateways.metis.api.PersonaGateway/GetPersona
```

### Scenario Workflow

```bash
# 1. Create a new scenario (using persona ID from previous step)
grpcurl -plaintext -d '{
  "name": "E-commerce checkout test",
  "description": "Test complete checkout flow",
  "persona_id": "YOUR_PERSONA_ID_FROM_ABOVE",
  "scenario_type": "SCENARIO_TYPE_REGRESSION",
  "initial_url": "https://shop.example.com",
  "objectives": [
    {
      "goal": "Add item to cart",
      "expectation": "Cart should show 1 item"
    },
    {
      "goal": "Complete checkout process",
      "expectation": "Order confirmation should be displayed"
    }
  ]
}' localhost:8080 metisloop.gateways.metis.api.ScenarioGateway/CreateScenario

# 2. Run the scenario (using scenario ID from create response)
grpcurl -plaintext -d '{
  "scenario_id": "YOUR_SCENARIO_ID_FROM_ABOVE"
}' localhost:8080 metisloop.gateways.metis.api.ScenarioGateway/RunScenario

# 3. Stream the run events (using run ID from run response)
grpcurl -plaintext -d '{
  "run_id": "YOUR_RUN_ID_FROM_ABOVE"
}' localhost:8080 metisloop.gateways.metis.api.ScenarioGateway/StreamScenarioRun
```

## Service Discovery

To explore available services and methods:

```bash
# List all services
grpcurl -plaintext localhost:8080 list

# Describe the PersonaGateway service
grpcurl -plaintext localhost:8080 describe metisloop.gateways.metis.api.PersonaGateway

# Describe the ScenarioGateway service
grpcurl -plaintext localhost:8080 describe metisloop.gateways.metis.api.ScenarioGateway
```















## Test Case

```shell
grpcurl -d '{
  "name": "Jane Doe", 
  "role": "developer", 
  "traits": ["TRAIT_TECH_SAVVY", "TRAIT_CURIOUS"]
}' platform-dev.metisloop.com:443 metisloop.gateways.metis.api.PersonaGateway/CreatePersona
```

```shell
grpcurl -d '{
  "name": "E-commerce checkout test",
  "description": "Test complete checkout flow",
  "persona_id": "2cbdecfa-891d-4987-9909-c10446692ccd",
  "scenario_type": "SCENARIO_TYPE_EXPLORATORY",
  "initial_url": "https://shop.example.com",
  "objectives": [
    {
      "goal": "Add item to cart",
      "expectation": "Cart should show 1 item"
    },
    {
      "goal": "Complete checkout process",
      "expectation": "Order confirmation should be displayed"
    }
  ]
}' platform-dev.metisloop.com:443 metisloop.gateways.metis.api.ScenarioGateway/CreateScenario
```

```shell
grpcurl -d '{
  "scenario_id": "e4c8663d-0d3f-4775-9abd-f2b9f2384628"
}' platform-dev.metisloop.com:443 metisloop.gateways.metis.api.ScenarioGateway/RunScenario
```

```shell
grpcurl  -d '{
  "run_id": "d4931fc1-c66b-444c-a861-49b72761dce9"
}' platform-dev.metisloop.com:443 metisloop.gateways.metis.api.ScenarioGateway/StreamScenarioRun
```

