# Services Domain Guide

## Service Architecture

Each service follows a three-module architecture:

```
services/{service-name}/
├── api/          # Proto definitions, client
├── app/          # Service implementation
└── db/           # Database, DAOs, migrations
```

## Creating a New Service

### 1. API Module (`services/{service}/api/`)

**Proto Definition** - `src/main/proto/metisloop/services/{service}/api/{service}_service.proto`:
```protobuf
service {Service}Service {
  rpc Create{Entity}(Create{Entity}Request) returns (Create{Entity}Response);
  rpc Get{Entity}(Get{Entity}Request) returns (Get{Entity}Response);
  rpc List{Entity}s(List{Entity}sRequest) returns (List{Entity}sResponse);
}

message {Entity} {
  string id = 1;
  string name = 2;
  google.protobuf.Timestamp created_at = 3;
}
```

**Service Client** - `src/main/kotlin/metisloop/services/{service}/api/{Service}ServiceClient.kt`:
```kotlin
class {Service}ServiceClient(vertx: Vertx, config: JsonObject) : AppClient(vertx) {
    fun create{Entity}(request: Create{Entity}Request): Create{Entity}Response
    fun service() = {Service}Service(this)
}
```

### 2. App Module (`services/{service}/app/`)

**Constants** - `{Service}Const.kt`:
```kotlin
object {Service}Const {
    object Config { const val APP_CONFIG = "{service}_config.json" }
    object VerticleAddress {
        const val WRITE_{SERVICE}_ADDRESS = "{service}.write.address"
        const val READ_{SERVICE}_ADDRESS = "{service}.read.address"
    }
}
```

**Main Service** - Uses `sendAndReceiveSafely` to forward requests to verticles

**Write Verticle** - Handles create/update/delete with validation and DAO calls

**Read Verticle** - Handles get/list operations

**Service App** - Registers verticles and gRPC service

### 3. DB Module (`services/{service}/db/`)

**DAO** - Start with in-memory placeholder, add TODOs for database operations
**DAO Factory** - Creates DAO instances with DSLContext
**Migration** - SQL schema in `src/main/resources/db/migration/{service}/`

### 4. Integration

**settings.gradle.kts**:
```kotlin
include(":services:{service}:api")
include(":services:{service}:app")
include(":services:{service}:db")
```

**TestHarness** - Add service startup and client creation methods

**Sandbox Test** - Demonstrate all service operations

## Key Patterns

- Use `sendAndReceiveSafely` for event bus communication
- Use `requireSuccess()` for proto status validation
- Start with placeholder DAOs, add TODOs for database implementation
- Follow existing service patterns (persona, scenario) for consistency