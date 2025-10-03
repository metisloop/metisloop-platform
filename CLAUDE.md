# CLAUDE.md

This file provides guidance to Claude Code when working with the Metisloop platform codebase.

## Quick Start

### Build Commands
```bash
./gradlew build              # Build all modules
./gradlew shadowJar          # Build deployable JARs
./gradlew test               # Run all tests
./gradlew :services:persona:app:test  # Test specific module
./format-protos.sh           # Format Protocol Buffer files
```

### Local Development
```bash
docker-compose up            # Start orchestrator + browseragent services
./start-local.sh             # Alternative startup script
```

### Environment Variables
Required environment variables (configure in `.env`):
- `GROQ_API_KEY` - Groq AI API key
- `OPENAI_API_KEY` - OpenAI API key
- `CLERK_API_KEY` - Clerk authentication key

## Architecture

### Platform Overview
Microservices platform built with **Kotlin**, **gRPC**, and **PostgreSQL**. Uses **Gradle** with JVM toolchain 21.

### Module Structure

**Services** (Core business logic microservices):
- `account` - User accounts and organizations
- `persona` - AI persona management
- `scenario` - Test scenario definitions
- `flow` - Workflow execution engine
- `model` - LLM interaction tracking
- `interview` - Interview session management
- `browseragent` - Browser automation agent (Python-based)

**Gateways**:
- `metis` - Main API gateway (port 8080)

**Workflow** (Event-driven workflow engine):
- `domain` - Workflow domain models
- `graph` - Graph-based workflow processing
- `controller` - Workflow orchestration
- `flows/` - Flow implementations:
  - `scenario-runner-v1` - Scenario execution
  - `interview-session-v1` - Interview sessions
  - `shared` - Common flow utilities

**Shared**:
- `lib` - Common libraries
- `tools` - Build and development tools
- `test` - Shared test utilities

**Orchestrator**:
- Service coordination and health management

**Tests**:
- `integration` - Integration tests
- `sandbox` - Sandbox testing
- `shared` - Shared test infrastructure

### Service Structure Pattern
Each service follows a consistent 3-layer architecture:
```
services/{service-name}/
  ├── api/          # gRPC service definitions (.proto files)
  ├── app/          # Application implementation (Vert.x verticles)
  └── db/           # Database migrations (Flyway) [if applicable]
```

### Technology Stack
- **Language**: Kotlin (JVM 21)
- **Communication**: gRPC with Protocol Buffers
- **Framework**: Vert.x (reactive, event-driven)
- **Database**: PostgreSQL with Flyway migrations
- **ORM**: JOOQ (type-safe SQL)
- **Testing**: JUnit 5 + Mockk
- **Deployment**: Shadow JAR + Docker
- **Browser Agent**: Python (browser-use library)

### Custom Gradle Plugins
Convention plugins in `buildSrc/`:
- `metisloop.api-build` - For API/proto modules (gRPC generation)
- `metisloop.app-build` - For application modules (shadowJar)
- `metisloop.db-build` - For database modules (Flyway + JOOQ)
- `metisloop.enable-*` - Feature-specific plugins (kotlin, protobuf, grpc, etc.)

### Deployment

**Docker Compose** (Local development):
- `orchestrator` - Java services + PostgreSQL (ports 8080, 5432)
- `browseragent` - Python browser agent (port 8110)

**Production** (Cloud Run):
- Single orchestrator container with embedded PostgreSQL
- BrowserAgent as separate Python service

## Database Conventions

### Table Naming
- **Use plural names**: `personas`, `flows`, `users` (not singular)
- **Prefix with service name**: All tables must be prefixed with their service name
  - ✅ `account_users`, `account_organizations`
  - ✅ `scenario_objectives`, `scenario_runs`
  - ✅ `persona_attributes`, `persona_weights`
  - ❌ `users`, `objectives` (missing service prefix)
- **Use snake_case**: All lowercase with underscores separating words
- **Child tables follow pattern**: `{parent_service}_{parent_entity}_{child_entity}`
  - Example: `interview_session_messages`, `flow_run_events`

### Column Naming
- **Primary keys**: Use `id` (auto-increment integer)
- **Business identifiers**: Use `{entity}_id` pattern (e.g., `user_id`, `flow_id`, `scenario_id`)
- **Foreign keys**: Match the referenced column name exactly
- **Timestamps**: Use `{action}_at` pattern (not `{action}_time`)
  - ✅ `created_at`, `updated_at`, `started_at`, `ended_at`, `completed_at`
  - ❌ `start_time`, `end_time`
- **Audit columns**: All tables should have `created_at` and `updated_at` TIMESTAMPTZ columns
- **Use descriptive names**: Avoid ambiguous names
  - ✅ `external_reference`, `attribute_name`, `message_content`
  - ❌ `ref`, `attribute`, `message`
- **Use snake_case**: All lowercase with underscores

### Data Types
- **IDs**: VARCHAR(40) for business identifiers (UUIDs/generated IDs)
- **Timestamps**: TIMESTAMPTZ (timezone-aware) with `NOT NULL DEFAULT NOW()`
- **Status fields**: Use ENUM types with schema qualification

### Enum Types
- **Schema-qualified**: All enums must use schema qualification
  - ✅ `account.user_role`, `flow.flow_run_status`, `persona.persona_status_type`
  - ❌ `user_role`, `flow_run_status` (unqualified)
- **Use IF NOT EXISTS**: Always wrap enum creation in DO blocks with existence checks
- **Naming**: Use `{context}_type` or `{entity}_status` patterns

### Indexes
- **Naming convention**: `idx_{table}_{column(s)}`
  - Example: `idx_account_users_subject_id`, `idx_flow_runs_external_reference`
- **Foreign keys**: Always index foreign key columns
- **Composite indexes**: Name includes all columns: `idx_{table}_{col1}_{col2}`
- **Use IF NOT EXISTS**: Prevent errors on re-runs

### Migrations
- **File naming**: `V{number}__{description}.sql` (Flyway convention)
- **Version numbers**: Start at V1, increment for each change
- **Consolidation**: When starting fresh, consolidate all changes into V1
- **Idempotent**: Use `IF NOT EXISTS` clauses for safe re-execution