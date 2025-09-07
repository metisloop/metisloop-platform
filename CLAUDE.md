# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Structure

This is a Kotlin-based microservices platform using Gradle, Vert.x, gRPC, and Protocol Buffers. The project follows a multi-module architecture:

- **Services**: Core business logic services (persona, flow, scenario)
- **Gateways**: API gateways that expose services externally (metis)
- **Workflow**: Workflow orchestration framework with controller, graph, and domain modules
- **Shared**: Common libraries, protocols, and utilities
- **Tests**: Integration tests, sandbox environments, and test utilities

## Development Commands

### Build Commands
```bash
./gradlew build                    # Full build and test
./gradlew assemble                 # Build without tests
./gradlew shadowJar               # Create fat JARs for deployment
./gradlew clean                   # Clean build artifacts
./gradlew generateDbStubs         # Generate database stubs from migrations
```

### Testing Commands
```bash
./gradlew test                    # Run all tests
./gradlew check                   # Run all verification tasks
./gradlew :tests:integration:test # Run integration tests only
./gradlew :<module>:test          # Run tests for specific module
```

### Code Quality Commands
```bash
./gradlew spotlessCheck           # Check code formatting
./gradlew spotlessApply           # Apply code formatting
./gradlew koverHtmlReport         # Generate test coverage report
```

### Docker Deployment
```bash
./gradlew shadowJar               # Build JARs first
docker build -t metisloop-platform .
docker run -p 8080:8080 metisloop-platform
```

## Architecture Overview

### Service Communication
- Services communicate via gRPC using Protocol Buffers
- Event-driven architecture using Vert.x event bus
- Services expose both client APIs and server implementations

### Key Components
- **PersonaService**: Manages persona entities with CRUD operations
- **FlowService**: Handles workflow execution flows
- **ScenarioService**: Manages test scenarios with objectives and execution runs
- **MetisGateway**: External API gateway on port 8080 exposing all services
- **WorkflowController**: Orchestrates workflow execution with graph-based routing

### Data Layer
- PostgreSQL database with JDBC connections
- Database migrations handled via `generateDbStubs` task
- Configuration via JSON files in `src/main/resources/`

### Protocol Buffers
- All service APIs defined in `.proto` files
- Located in `*/src/main/proto/` directories
- Shared types in `shared/proto/` module

## Module Dependencies
- API modules contain service definitions and clients
- APP modules contain service implementations
- Gateway modules depend on service API modules
- Workflow modules are self-contained with domain-specific logic

## Configuration
- Service configs in `*_config.json` files
- Environment variables for database connections (JDBC_URL, JDBC_USER, JDBC_PASSWORD)
- Vert.x configuration via JsonObject

## Testing Strategy
- Integration tests in `tests/integration/`
- Sandbox environments in `tests/sandbox/`
- Unit tests co-located with source code
- Test coverage via Kover plugin
- TestHarness provides service startup and client creation for testing

## Domain-Specific Implementation Guides

This CLAUDE.md provides an overview of the platform architecture and development commands. For detailed implementation guides, see the domain-specific documentation:

### 📋 [Services Implementation Guide](./services/CLAUDE.md)
Comprehensive guide for creating new microservices including:
- Complete service architecture (api/app/db modules)
- Step-by-step implementation templates
- Proto definitions, clients, verticles, and DAOs
- Database integration with jOOQ and Flyway
- Testing patterns and sandbox creation

### 🔄 [Workflow Framework Guide](./workflow/CLAUDE.md)
Complete guide for creating workflow flows including:
- Graph-based workflow orchestration
- Flow domain implementations with complex routing
- Custom node types and decision logic
- Proto input/output definitions
- Integration with workflow controller

### 🌐 [Gateway Integration Guide](./gateways/CLAUDE.md)
Detailed guide for integrating services with the Metis API gateway including:
- Gateway proto definitions for external APIs
- Request/response transformation patterns
- Read/write verticles with type mapping
- Authentication, authorization, and rate limiting
- Advanced gateway patterns and testing

## Quick Reference - Creating New Components

### New Service
1. Create service modules: `services/{service}/{api,app,db}/`
2. Follow templates in [Services Guide](./services/CLAUDE.md)
3. Add to `settings.gradle.kts` and TestHarness
4. Create sandbox test

### New Workflow Flow
1. Create flow module: `workflow/flows/{flow-name}-v1/`
2. Implement domain class extending `WorkflowDomain`
3. Define input proto and graph structure
4. Register with workflow controller

### Gateway Integration
1. Create gateway proto in `gateways/metis/api/`
2. Implement gateway verticles in `gateways/metis/app/api/{service}/`
3. Add type mapping functions
4. Register in `MetisGatewayApp`