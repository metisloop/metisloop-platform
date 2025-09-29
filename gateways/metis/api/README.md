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

```shell
grpcurl -H "metis-user-id: 1234" -d '{
  "name": "Fidgety Felix",
  "description": "A persona who is easily distracted and often anxious, quickly shifting focus between tasks and worrying about details.",
  "weight_details": [
    { "name": "distraction", "description": "Easily loses focus or gets sidetracked" },
    { "name": "nervousness", "description": "Prone to anxiety and worry" },
    { "name": "confidence", "description": "Low confidence under pressure" }
  ]
}' platform-dev.metisloop.com:443 metisloop.gateways.metis.api.PersonaGateway/GenerateWeights
```

```shell
grpcurl -H "metis-user-id: 1234" -d '{
  "name": "Fidgety Felix",
  "description": "A persona who is easily distracted and often anxious, quickly shifting focus between tasks and worrying about details.",
  "weights": [
    { "name": "distraction", "weight": 85 },
    { "name": "nervousness", "weight": 90 },
    { "name": "confidence", "weight": 40 }
  ]
}' platform-dev.metisloop.com:443 metisloop.gateways.metis.api.PersonaGateway/GenerateAttributes

```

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


## AccountGateway Commands

```bash
grpcurl -plaintext -d '{
  "sub_id": "user_32pgVpiyBULfpjGHc0RnGauTzaw"
}' platform-dev.metisloop.com:443 metisloop.gateways.metis.api.AccountGateway/LoginUser

```

```bash
grpcurl -plaintext -d '{
  "id": "user-123"
}' localhost:8080 metisloop.gateways.metis.api.AccountGateway/GetUser
```

```bash
grpcurl -plaintext -d '{
  "user_id": "user-123",
  "updates": {
    "role": "USER_ROLE_ADMIN"
  }
}' localhost:8080 metisloop.gateways.metis.api.AccountGateway/UpdateUser
```

```shell
grpcurl -plaintext -d '{
  "id": "org-456"
}' localhost:8080 metisloop.gateways.metis.api.AccountGateway/GetOrganization

```

```shell
grpcurl -plaintext -d '{
  "organization_id": "org-456",
  "updates": {
    "name": "New Org Name",
    "domain": "example.com"
  }
}' localhost:8080 metisloop.gateways.metis.api.AccountGateway/UpdateOrganization

```
grpcurl -plaintext -d '{
"organization_id": "org-456"
}' localhost:8080 metisloop.gateways.metis.api.AccountGateway/ListOrganizationUsers

```shell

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
  "description": "Navigate Wikipedia",
  "persona_id": "ccf4922e-5634-43dc-a959-e2f0706d159d",
  "scenario_type": "SCENARIO_TYPE_REGRESSION",
  "initial_url": "https://www.wikipedia.org/",
  "objectives": [
    {
      "goal": "Find an article on the current president of America",
      "assertion": "An article was displayed for Donald Trump"
    }
  ]
}' platform-dev.metisloop.com:443 metisloop.gateways.metis.api.ScenarioGateway/CreateScenario
```

```shell
grpcurl -d '{
  "scenario_id": "c3aab087-4564-432e-a2b5-200d169955a2"
}' platform-dev.metisloop.com:443 metisloop.gateways.metis.api.ScenarioGateway/RunScenario
```

```shell
grpcurl  -d '{
  "run_id": "a7e8d380-6efb-4724-b319-59822d44a8f2"
}' platform-dev.metisloop.com:443 metisloop.gateways.metis.api.ScenarioGateway/StreamScenarioRun
```

