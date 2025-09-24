# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Build and Development Commands

### Build Commands
- `./gradlew build` - Build all modules
- `./gradlew shadowJar` - Build application JARs for deployment
- `./gradlew test` - Run all tests
- `./gradlew :services:persona:app:test` - Run tests for a specific module

### Code Quality
- `./format-protos.sh` - Format Protocol Buffer files using buf
- Tests use JUnit 5 platform with Mockk for mocking

### Docker Commands
- `docker build -t metisloop-platform .` - Build Docker image
- `docker run -p 8080:8080 -e GROQ_API_KEY=xxx -e OPENAI_API_KEY=sk-xxx metisloop-platform` - Run container

## Architecture Overview

### Module Structure
This is a microservices platform built with Kotlin and Gradle, organized into:

- **Services**: Core business logic microservices (persona, scenario, account, flow, model, browseragent)
- **Gateways**: API gateways that expose services (metis gateway on port 8080)
- **Workflow**: Event-driven workflow engine with domain models, graph processing, and flow implementations
- **Shared**: Common libraries and tools
- **Tests**: Integration and sandbox testing modules
- **Orchestrator**: Service coordination

### Service Architecture Pattern
Each service follows a consistent 3-layer structure:
- `/api` - gRPC service definitions and Protocol Buffers
- `/app` - Application implementation with main class
- `/db` - Database schemas and migrations (where applicable)

### Key Technologies
- **Kotlin** with JVM toolchain 21
- **gRPC** for inter-service communication
- **Protocol Buffers** for message definitions
- **Vert.x** framework (based on test dependencies)
- **PostgreSQL** database in Docker container
- **Shadow JAR** plugin for executable deployments

### Custom Gradle Plugins
The build uses custom convention plugins in `buildSrc/`:
- `metisloop.app-build` - For application modules with shadowJar
- `metisloop.api-build` - For API/proto modules
- `metisloop.db-build` - For database modules
- `metisloop.enable-*` - Feature-specific configurations

### Service Communication
Services communicate via gRPC with Protocol Buffer definitions. The Metis Gateway (port 8080) serves as the main entry point, with internal services like Persona Service running on port 8085.

### Workflow Engine
The workflow system provides:
- Domain models for workflow lifecycle and nodes
- Graph-based workflow processing
- Controller for workflow orchestration
- Specific flow implementations (scenario-runner-v1, regression-steps-v1)

### Environment Configuration
- Requires `GROQ_API_KEY` and `OPENAI_API_KEY` environment variables
- PostgreSQL database runs in Docker container with `metisloop` database
- Services auto-orchestrated with health checks in Docker