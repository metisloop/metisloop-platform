# Metis Gateway API

This document provides `grpcurl` commands to interact with all the PersonaGateway services running on port 8080.

## Prerequisites

Install `grpcurl` if you haven't already:
```bash
# macOS
brew install grpcurl

# Linux
go install github.com/fullstorydev/grpcurl/cmd/grpcurl@latest
```

## gRPC Service Commands

### 1. List Personas

```bash
grpcurl -plaintext localhost:8080 metisloop.gateways.metis.api.PersonaGateway/ListPersonas
```

### 2. Create Persona

```bash
grpcurl -plaintext -d '{
  "name": "John Doe", 
  "role": "developer", 
  "traits": ["TRAIT_TECH_SAVVY", "TRAIT_CURIOUS"]
}' localhost:8080 metisloop.gateways.metis.api.PersonaGateway/CreatePersona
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

## Available Traits

- `TRAIT_UNSPECIFIED` (0)
- `TRAIT_TECH_SAVVY` (1)
- `TRAIT_NOVICE` (2)
- `TRAIT_CURIOUS` (3)

## Usage Examples

### Complete Workflow Example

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

# 4. Delete persona (replace with actual ID)
grpcurl -plaintext -d '{
  "id": "replace-with-actual-id"
}' localhost:8080 metisloop.gateways.metis.api.PersonaGateway/DeletePersona
```

### Service Discovery

To explore available services and methods:

```bash
# List all services
grpcurl -plaintext localhost:8080 list

# Describe the PersonaGateway service
grpcurl -plaintext localhost:8080 describe metisloop.gateways.metis.api.PersonaGateway
```