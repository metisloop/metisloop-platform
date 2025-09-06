# Metisloop Platform Development Guide

## Architecture Overview

The Metisloop platform uses a microservices architecture with:
- **Services**: Business logic microservices with database isolation
- **Gateways**: API gateways that expose services to external clients
- **Shared Libraries**: Common infrastructure, utilities, and build plugins

### Service Structure Pattern
```
services/{service-name}/
├── api/           # gRPC protobuf definitions and generated clients
├── db/            # Database schema, migrations, and JOOQ stubs
└── app/           # Service implementation with verticles
```

### Gateway Structure Pattern
```
gateways/{gateway-name}/
├── api/           # Gateway-specific protobuf definitions
└── app/           # Gateway implementation and service proxying
```

### Workflow Module Structure Pattern
```
workflow/
├── domain/        # Core domain abstractions and interfaces
├── graph/         # Workflow structure and execution engine  
├── controller/    # Workflow orchestration and lifecycle management
└── flows/
    ├── shared/    # Common flow utilities and base classes
    └── {flow-name}/ # Individual workflow flow implementations
```

## Creating a New Service

### 1. Directory Structure
Create the following structure:
```
services/myservice/
├── api/
│   ├── build.gradle.kts
│   └── src/main/proto/metisloop/services/myservice/api/
│       └── myservice_service.proto
├── db/
│   ├── build.gradle.kts
│   └── src/main/
│       ├── kotlin/metisloop/services/myservice/db/
│       │   └── MyServiceDbConst.kt
│       └── resources/db/migration/
│           └── V1__myservice_table.sql
└── app/
    ├── build.gradle.kts
    └── src/main/kotlin/metisloop/services/myservice/
        ├── MyServiceConst.kt
        └── app/
            ├── MyServiceApp.kt
            ├── api/
            │   ├── MyServiceService.kt
            │   ├── MyServiceReadVerticle.kt
            │   ├── MyServiceWriteVerticle.kt
            │   └── MyServiceMapper.kt
            └── db/
                ├── MyServiceDaoFactory.kt
                └── MyServiceDao.kt
```

### 2. Build Configuration Files

#### services/myservice/api/build.gradle.kts
```kotlin
plugins {
    id("metisloop.api-build")
}

dependencies{
    implementation(project(":shared:api"))
    implementation(project(":shared:lib"))
}
```

#### services/myservice/db/build.gradle.kts
```kotlin
plugins {
    id("metisloop.db-build")
}

dependencies {
    api(project(":shared:tools"))
}

migrationBuild {
    packageName = "metisloop.services.myservice.db"
    schema = "myservice"
}
```

#### services/myservice/app/build.gradle.kts
```kotlin
plugins {
    id("metisloop.app-build")
}
dependencies{
    api(project(":services:myservice:api"))
    api(project(":services:myservice:db"))
    api(project(":shared:api"))
    api(project(":shared:lib"))
}

shadowJarConfig {
    mainClass = "metisloop.services.myservice.app.MyServiceAppKt"
}
```

### 3. Settings.gradle.kts Update
Add to `settings.gradle.kts`:
```kotlin
include("services:myservice:api")
include("services:myservice:app")
include("services:myservice:db")
```

### 4. gRPC Service Definition

#### services/myservice/api/src/main/proto/metisloop/services/myservice/api/myservice_service.proto
```protobuf
syntax = "proto3";

package metisloop.services.myservice.api;

import "google/protobuf/timestamp.proto";
import "metisloop/shared/api/types.proto";

option java_multiple_files = true;

service MyService {
  rpc GetItem(GetItemRequest) returns (GetItemResponse);
  rpc ListItems(ListItemsRequest) returns (ListItemsResponse);
  rpc CreateItem(CreateItemRequest) returns (CreateItemResponse);
  rpc DeleteItem(DeleteItemRequest) returns (DeleteItemResponse);
}

message Item {
  string id = 1;
  string name = 2;
  google.protobuf.Timestamp created_at = 3;
  google.protobuf.Timestamp updated_at = 4;
}

message GetItemRequest {
  string id = 1;
}

message GetItemResponse {
  metisloop.shared.api.ResponseStatus status = 1;
  Item item = 2;
}

message ListItemsRequest {}

message ListItemsResponse {
  metisloop.shared.api.ResponseStatus status = 1;
  repeated Item items = 2;
}

message CreateItemRequest {
  string name = 1;
}

message CreateItemResponse {
  metisloop.shared.api.ResponseStatus status = 1;
  Item item = 2;
}

message DeleteItemRequest {
  string id = 1;
}

message DeleteItemResponse {
  metisloop.shared.api.ResponseStatus status = 1;
}
```

### 5. Database Schema and Migration

#### services/myservice/db/src/main/resources/db/migration/V1__myservice_table.sql
```sql
-- Main items table
CREATE TABLE IF NOT EXISTS items (
    id          SERIAL PRIMARY KEY,
    item_id     VARCHAR(255) UNIQUE NOT NULL,
    name        VARCHAR(255) NOT NULL,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);
```

#### services/myservice/db/src/main/kotlin/metisloop/services/myservice/db/MyServiceDbConst.kt
```kotlin
package metisloop.services.myservice.db

object MyServiceDbConst {
    const val SCHEMA = "myservice"
}
```

### 6. Service Constants

#### services/myservice/app/src/main/kotlin/metisloop/services/myservice/MyServiceConst.kt
```kotlin
package metisloop.services.myservice

object MyServiceConst {
    object Config {
        const val APP_CONFIG = "myservice_config.json"
    }
    
    object VerticleAddress {
        const val READ_MYSERVICE_ADDRESS = "myservice.read"
        const val WRITE_MYSERVICE_ADDRESS = "myservice.write"
    }
}
```

### 7. Database Layer

#### services/myservice/app/src/main/kotlin/metisloop/services/myservice/app/db/MyServiceDaoFactory.kt
```kotlin
package metisloop.services.myservice.app.db

import metisloop.shared.lib.db.DaoFactory
import org.jooq.DSLContext

class MyServiceDaoFactory(dslContext: DSLContext) : DaoFactory(dslContext) {
    fun createMyServiceDao() = MyServiceDao(context())
}
```

#### services/myservice/app/src/main/kotlin/metisloop/services/myservice/app/db/MyServiceDao.kt
```kotlin
package metisloop.services.myservice.app.db

import java.time.OffsetDateTime
import java.util.UUID
import metisloop.services.myservice.db.tables.records.ItemsRecord
import metisloop.services.myservice.db.tables.references.ITEMS
import metisloop.shared.lib.db.Dao
import org.jooq.DSLContext

class MyServiceDao(dslContext: DSLContext) : Dao(dslContext) {

    fun insert(
        itemId: String = UUID.randomUUID().toString(),
        name: String,
    ) = withTransactionReturning {
        it.insertInto(ITEMS)
            .set(ITEMS.ITEM_ID, itemId)
            .set(ITEMS.NAME, name)
            .execute()
        itemId
    }

    fun findByItemId(itemId: String): ItemsRecord? {
        return dslContext.selectFrom(ITEMS).where(ITEMS.ITEM_ID.eq(itemId)).fetchOne()
    }

    fun findAll(): List<ItemsRecord> {
        return dslContext.selectFrom(ITEMS).orderBy(ITEMS.CREATED_AT.desc()).fetch()
    }

    fun deleteByItemId(itemId: String) = withTransaction {
        it.deleteFrom(ITEMS).where(ITEMS.ITEM_ID.eq(itemId)).execute()
    }
}
```

### 8. Service Implementation

#### services/myservice/app/src/main/kotlin/metisloop/services/myservice/app/api/MyServiceService.kt
```kotlin
package metisloop.services.myservice.app.api

import io.vertx.core.eventbus.EventBus
import metisloop.services.myservice.MyServiceConst
import metisloop.services.myservice.api.*
import metisloop.shared.api.ext.failStatus
import metisloop.shared.api.status.StatusErrors.INTERNAL_ERROR_STATUS_ERROR
import metisloop.shared.lib.verticle.sendAndReceiveSafely

class MyServiceService(val eventBus: EventBus) :
    MyServiceGrpcKt.MyServiceCoroutineImplBase() {

    private val writeAddress = MyServiceConst.VerticleAddress.WRITE_MYSERVICE_ADDRESS
    private val readAddress = MyServiceConst.VerticleAddress.READ_MYSERVICE_ADDRESS

    override suspend fun createItem(request: CreateItemRequest): CreateItemResponse =
        sendAndReceiveSafely(
            eventBus,
            writeAddress,
            request,
            onError = { error ->
                createItemResponse { this.status = failStatus(INTERNAL_ERROR_STATUS_ERROR) }
            },
        )

    override suspend fun deleteItem(request: DeleteItemRequest): DeleteItemResponse =
        sendAndReceiveSafely(
            eventBus,
            writeAddress,
            request,
            onError = { error ->
                deleteItemResponse { this.status = failStatus(INTERNAL_ERROR_STATUS_ERROR) }
            },
        )

    override suspend fun getItem(request: GetItemRequest): GetItemResponse =
        sendAndReceiveSafely(
            eventBus,
            readAddress,
            request,
            onError = { error ->
                getItemResponse { this.status = failStatus(INTERNAL_ERROR_STATUS_ERROR) }
            },
        )

    override suspend fun listItems(request: ListItemsRequest): ListItemsResponse =
        sendAndReceiveSafely(
            eventBus,
            readAddress,
            request,
            onError = { error ->
                listItemsResponse { this.status = failStatus(INTERNAL_ERROR_STATUS_ERROR) }
            },
        )
}
```

### 9. Read/Write Verticles

#### services/myservice/app/src/main/kotlin/metisloop/services/myservice/app/api/MyServiceReadVerticle.kt
```kotlin
package metisloop.services.myservice.app.api

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.services.myservice.MyServiceConst
import metisloop.services.myservice.api.*
import metisloop.services.myservice.app.db.MyServiceDaoFactory
import metisloop.shared.api.ext.failStatus
import metisloop.shared.api.ext.successStatus
import metisloop.shared.api.status.StatusErrors
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

class MyServiceReadVerticle(daoFactory: MyServiceDaoFactory) : BaseVerticle() {

    private val dao = daoFactory.createMyServiceDao()

    override fun resolveAddress(config: JsonObject): String {
        return MyServiceConst.VerticleAddress.READ_MYSERVICE_ADDRESS
    }

    @MessageHandler
    suspend fun onGetItemRequest(message: Message<GetItemRequest>) {
        val request = message.body()
        
        val itemRecord = dao.findByItemId(request.id)
        if (itemRecord == null) {
            return message.reply(
                getItemResponse { this.status = failStatus(StatusErrors.NOT_FOUND_STATUS_ERROR) }
            )
        }

        val item = MyServiceMapper.toProtoItem(itemRecord)
        message.reply(
            getItemResponse {
                this.status = successStatus()
                this.item = item
            }
        )
    }

    @MessageHandler
    suspend fun onListItemsRequest(message: Message<ListItemsRequest>) {
        val itemRecords = dao.findAll()
        val items = itemRecords.map { MyServiceMapper.toProtoItem(it) }

        message.reply(
            listItemsResponse {
                this.status = successStatus()
                this.items.addAll(items)
            }
        )
    }
}
```

#### services/myservice/app/src/main/kotlin/metisloop/services/myservice/app/api/MyServiceWriteVerticle.kt
```kotlin
package metisloop.services.myservice.app.api

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.services.myservice.MyServiceConst
import metisloop.services.myservice.api.*
import metisloop.services.myservice.app.db.MyServiceDaoFactory
import metisloop.shared.api.ext.failStatus
import metisloop.shared.api.ext.successStatus
import metisloop.shared.api.status.StatusErrors
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

class MyServiceWriteVerticle(daoFactory: MyServiceDaoFactory) : BaseVerticle() {

    private val dao = daoFactory.createMyServiceDao()

    override fun resolveAddress(config: JsonObject): String {
        return MyServiceConst.VerticleAddress.WRITE_MYSERVICE_ADDRESS
    }

    @MessageHandler
    fun onCreateItemRequest(message: Message<CreateItemRequest>) {
        val request = message.body()
        
        if (request.name.isBlank()) {
            return message.reply(
                createItemResponse {
                    this.status = failStatus(StatusErrors.VALIDATION_STATUS_ERROR)
                }
            )
        }

        val itemId = dao.insert(name = request.name)
        val createdItem = dao.findByItemId(itemId)
        
        if (createdItem != null) {
            val response = createItemResponse {
                this.status = successStatus()
                this.item = MyServiceMapper.toProtoItem(createdItem)
            }
            message.reply(response)
        } else {
            message.reply(
                createItemResponse {
                    this.status = failStatus(StatusErrors.INTERNAL_ERROR_STATUS_ERROR)
                }
            )
        }
    }

    @MessageHandler
    fun onDeleteItemRequest(message: Message<DeleteItemRequest>) {
        val request = message.body()
        
        val existingItem = dao.findByItemId(request.id)
        if (existingItem == null) {
            return message.reply(
                deleteItemResponse {
                    this.status = failStatus(StatusErrors.NOT_FOUND_STATUS_ERROR)
                }
            )
        }

        dao.deleteByItemId(request.id)
        message.reply(deleteItemResponse { this.status = successStatus() })
    }
}
```

### 10. Data Mapper

#### services/myservice/app/src/main/kotlin/metisloop/services/myservice/app/api/MyServiceMapper.kt
```kotlin
package metisloop.services.myservice.app.api

import metisloop.services.myservice.api.Item
import metisloop.services.myservice.api.item
import metisloop.services.myservice.db.tables.records.ItemsRecord
import metisloop.shared.lib.ext.toTimestamp

object MyServiceMapper {
    fun toProtoItem(record: ItemsRecord): Item = item {
        id = record.itemId ?: ""
        name = record.name ?: ""
        createdAt = record.createdAt?.toTimestamp()
        updatedAt = record.updatedAt?.toTimestamp()
    }
}
```

### 11. Service Main Application

#### services/myservice/app/src/main/kotlin/metisloop/services/myservice/app/MyServiceApp.kt
```kotlin
package metisloop.services.myservice.app

import io.vertx.core.Vertx
import io.vertx.core.VertxOptions
import io.vertx.core.json.JsonObject
import metisloop.services.myservice.MyServiceConst.Config.APP_CONFIG
import metisloop.services.myservice.app.api.*
import metisloop.services.myservice.app.db.MyServiceDaoFactory
import metisloop.services.myservice.db.MyServiceDbConst
import metisloop.shared.lib.SharedConst
import metisloop.shared.lib.app.*
import metisloop.shared.lib.db.createDslContext
import metisloop.shared.tools.db.DbMigrator

class MyServiceApp(vertxOptions: VertxOptions = VertxOptions()) : App(vertxOptions) {

    override fun beforeApp(cfg: JsonObject) {
        val dbSchema = MyServiceDbConst.SCHEMA
        logger.info("Starting migration for schema $dbSchema")
        val jdbcUrl = cfg.getString(SharedConst.Env.JDBC_URL)
        val jdbcUser = cfg.getString(SharedConst.Env.JDBC_USER)
        val jdbcPassword = cfg.getString(SharedConst.Env.JDBC_PASSWORD)
        val dbMigrator = DbMigrator(jdbcUrl, jdbcUser, jdbcPassword, dbSchema)
        dbMigrator.migrate()
        logger.info("Database migration completed for schema $dbSchema")
    }

    override fun buildApp(builder: AppBuilder, vertx: Vertx, cfg: JsonObject) {
        val dslContext = createDslContext(cfg, 10)
        val daoFactory = MyServiceDaoFactory(dslContext)

        builder.apply {
            addWorker { MyServiceWriteVerticle(daoFactory) }
            addWorker { MyServiceReadVerticle(daoFactory) }
            addGrpcService(MyServiceService(vertx.eventBus()))
        }
    }
}

fun main() {
    val options: VertxOptions = VertxOptions().setEventLoopPoolSize(5).setWorkerPoolSize(10)
    val adapter = MyServiceApp(options)
    adapter.start(createEnvConfigStore(), createFileConfigStore(APP_CONFIG))
}
```

## Creating a New Gateway

### 1. Directory Structure
```
gateways/mygateway/
├── api/
│   ├── build.gradle.kts
│   └── src/main/proto/metisloop/gateways/mygateway/api/
│       └── mygateway_service.proto
└── app/
    ├── build.gradle.kts
    └── src/main/kotlin/metisloop/gateways/mygateway/
        ├── MyGatewayConst.kt
        └── app/
            ├── MyGatewayApp.kt
            └── api/
                ├── MyGateway.kt
                ├── MyGatewayReadVerticle.kt
                └── MyGatewayWriteVerticle.kt
```

### 2. Gateway Build Configuration

#### gateways/mygateway/api/build.gradle.kts
```kotlin
plugins {
    id("metisloop.api-build")
}

dependencies{
    implementation(project(":shared:api"))
    implementation(project(":shared:lib"))
}
```

#### gateways/mygateway/app/build.gradle.kts
```kotlin
plugins {
    id("metisloop.app-build")
}
dependencies{
    api(project(":shared:lib"))
    api(project(":shared:api"))
    api(project(":services:myservice:api"))
    api(project(":gateways:mygateway:api"))
}

shadowJarConfig {
    mainClass = "metisloop.gateways.mygateway.app.MyGatewayAppKt"
}
```

### 3. Gateway gRPC Service Definition

#### gateways/mygateway/api/src/main/proto/metisloop/gateways/mygateway/api/mygateway_service.proto
```protobuf
syntax = "proto3";

package metisloop.gateways.mygateway.api;

import "metisloop/shared/api/types.proto";

option java_multiple_files = true;

service MyGateway {
  rpc GetItem(GetItemRequest) returns (GetItemResponse);
  rpc ListItems(ListItemsRequest) returns (ListItemsResponse);
  rpc CreateItem(CreateItemRequest) returns (CreateItemResponse);
  rpc DeleteItem(DeleteItemRequest) returns (DeleteItemResponse);
}

message Item {
  string id = 1;
  string name = 2;
}

message GetItemRequest {
  string id = 1;
}

message GetItemResponse {
  metisloop.shared.api.ResponseStatus status = 1;
  Item item = 2;
}

// ... other message definitions similar to service
```

### 4. Gateway Implementation

#### gateways/mygateway/app/src/main/kotlin/metisloop/gateways/mygateway/MyGatewayConst.kt
```kotlin
package metisloop.gateways.mygateway

object MyGatewayConst {
    object Config {
        const val APP_CONFIG = "mygateway_config.json"
    }
    
    object VerticleAddress {
        const val READ_GATEWAY_ADDRESS = "mygateway.read"
        const val WRITE_GATEWAY_ADDRESS = "mygateway.write"
    }
}
```

#### gateways/mygateway/app/src/main/kotlin/metisloop/gateways/mygateway/app/api/MyGateway.kt
```kotlin
package metisloop.gateways.mygateway.app.api

import io.vertx.core.eventbus.EventBus
import metisloop.gateways.mygateway.MyGatewayConst
import metisloop.gateways.mygateway.api.*
import metisloop.shared.api.ext.failStatus
import metisloop.shared.api.status.StatusErrors.INTERNAL_ERROR_STATUS_ERROR
import metisloop.shared.lib.verticle.sendAndReceiveSafely

class MyGateway(val eventBus: EventBus) :
    MyGatewayGrpcKt.MyGatewayCoroutineImplBase() {

    private val writeAddress = MyGatewayConst.VerticleAddress.WRITE_GATEWAY_ADDRESS
    private val readAddress = MyGatewayConst.VerticleAddress.READ_GATEWAY_ADDRESS

    override suspend fun createItem(request: CreateItemRequest): CreateItemResponse =
        sendAndReceiveSafely(
            eventBus,
            writeAddress,
            request,
            onError = { error ->
                createItemResponse { this.status = failStatus(INTERNAL_ERROR_STATUS_ERROR) }
            },
        )

    // ... other gateway methods
}
```

#### gateways/mygateway/app/src/main/kotlin/metisloop/gateways/mygateway/app/MyGatewayApp.kt
```kotlin
package metisloop.gateways.mygateway.app

import io.vertx.core.Vertx
import io.vertx.core.VertxOptions
import io.vertx.core.json.JsonObject
import metisloop.gateways.mygateway.MyGatewayConst.Config.APP_CONFIG
import metisloop.gateways.mygateway.app.api.*
import metisloop.services.myservice.api.MyServiceClient
import metisloop.shared.lib.app.*

class MyGatewayApp(vertxOptions: VertxOptions = VertxOptions()) : App(vertxOptions) {

    override fun buildApp(builder: AppBuilder, vertx: Vertx, cfg: JsonObject) {
        val myServiceClient = MyServiceClient(vertx, cfg)
        
        builder.apply {
            addWorker { MyGatewayReadVerticle(myServiceClient) }
            addWorker { MyGatewayWriteVerticle(myServiceClient) }
            addGrpcService(MyGateway(vertx.eventBus()))
        }
    }
}

fun main() {
    val options: VertxOptions = VertxOptions().setEventLoopPoolSize(5).setWorkerPoolSize(10)
    val adapter = MyGatewayApp(options)
    adapter.start(createEnvConfigStore(), createFileConfigStore(APP_CONFIG))
}
```

## Essential Commands

### Database Operations
```bash
# Generate database stubs from migrations
./gradlew :services:myservice:db:generateDbStubs

# Run migrations for a specific service
./gradlew :services:myservice:db:flywayMigrate
```

### Build Operations
```bash
# Build all services
./gradlew build

# Build and create JAR for specific service
./gradlew :services:myservice:app:shadowJar

# Build and create JAR for specific gateway
./gradlew :gateways:mygateway:app:shadowJar
```

### Running Services
```bash
# Run service locally
java -jar services/myservice/app/build/libs/myservice-app-all.jar

# Run gateway locally
java -jar gateways/mygateway/app/build/libs/mygateway-app-all.jar
```

## Key Architectural Patterns

### 1. Schema Isolation
- Each service has its own database schema
- Migrations are service-specific and isolated
- JOOQ code generation creates type-safe database access

### 2. Read/Write Separation
- **Read Verticles**: Handle queries and read operations
- **Write Verticles**: Handle create, update, delete operations
- Enables independent scaling of read vs write workloads

### 3. Event Bus Communication
- gRPC services communicate with verticles via Vert.x event bus
- Asynchronous, non-blocking message passing
- Type-safe message handling with `@MessageHandler` annotation

### 4. Gateway Pattern
- Gateways expose simplified APIs to external clients
- Gateways proxy requests to appropriate microservices
- Protocol translation between external and internal APIs

### 5. Dependency Management
- Shared libraries provide common infrastructure
- Service APIs are consumed as dependencies
- Clear separation between API contracts and implementations

### 6. Transaction Management
- Database operations wrapped in transactions
- `withTransaction` and `withTransactionReturning` patterns
- Automatic rollback on exceptions

## Creating a New Workflow Flow

The workflow system implements an **Event Sourcing + CQRS** pattern with fluent DSL for defining workflow graphs. Each flow follows a strict pattern of domain events, aggregate state, and step verticles.

### Workflow Flow Architecture

```
workflow/flows/{flow-name}/
├── build.gradle.kts
└── src/main/
    ├── proto/metisloop/workflows/flows/{flowname}/domain/
    │   ├── input.proto      # Flow input with oneof pattern
    │   ├── aggregate.proto  # Event-sourced aggregate state
    │   └── event.proto      # Domain events
    └── kotlin/metisloop/workflows/flows/{flowname}/
        ├── {FlowName}Domain.kt         # Event sourcing logic
        ├── {FlowName}Builder.kt        # Workflow graph definition
        └── steps/
            ├── {FlowName}Steps.kt      # Step registry
            └── Step*.kt                # Individual step implementations
```

### 1. Directory Structure
Create the following structure for a new flow (example: `user-onboarding-v1`):
```
workflow/flows/user-onboarding-v1/
├── build.gradle.kts
└── src/main/
    ├── proto/metisloop/workflows/flows/useronboarding/domain/
    │   ├── input.proto
    │   ├── aggregate.proto
    │   └── event.proto
    └── kotlin/metisloop/workflows/flows/useronboarding/
        ├── UserOnboardingDomain.kt
        ├── UserOnboardingBuilder.kt
        └── steps/
            ├── UserOnboardingSteps.kt
            ├── InitializeOnboarding.kt
            ├── ValidateUserInfo.kt
            └── CompleteOnboarding.kt
```

### 2. Build Configuration

#### workflow/flows/user-onboarding-v1/build.gradle.kts
```kotlin
plugins {
    id("metisloop.enable-protobuf")
    id("metisloop.enable-tests")
}

dependencies {
    api(project(":workflow:flows:shared"))
}
```

### 3. Settings.gradle.kts Update
Add to `settings.gradle.kts`:
```kotlin
include("workflow:flows:user-onboarding-v1")
```

### 4. Update Flow Registry Constants

#### workflow/flows/shared/src/main/kotlin/metisloop/workflow/flows/shared/FlowConst.kt
```kotlin
package metisloop.workflow.flows.shared

object FlowConst {
    object FlowName {
        const val SCENARIO_SIMULATION_V1 = "scenario-simulation-v1"
        const val USER_ONBOARDING_V1 = "user-onboarding-v1"  // Add new flow
    }
}
```

### 5. Protobuf Schema Definitions

#### workflow/flows/user-onboarding-v1/src/main/proto/metisloop/workflows/flows/useronboarding/domain/input.proto
```protobuf
syntax = "proto3";

package metisloop.workflows.flows.useronboarding.domain;

option java_multiple_files = true;

message UserOnboardingInput {
  oneof input {
    StandardOnboarding standard_onboarding = 1;
    QuickOnboarding quick_onboarding = 2;
    // Add more oneof options for different initialization paths
  }

  message StandardOnboarding {
    string user_email = 1;
    string user_name = 2;
    string company_name = 3;
    string role = 4;
  }

  message QuickOnboarding {
    string user_email = 1;
    bool skip_optional_steps = 2;
  }
}
```

#### workflow/flows/user-onboarding-v1/src/main/proto/metisloop/workflows/flows/useronboarding/domain/aggregate.proto
```protobuf
syntax = "proto3";

package metisloop.workflows.flows.useronboarding.domain;

option java_multiple_files = true;

message UserOnboardingAggregate {
  string user_email = 1;
  string user_name = 2;
  string company_name = 3;
  string role = 4;
  bool quick_mode = 5;
  
  // Flow state tracking
  int32 current_step_index = 6;
  bool onboarding_complete = 7;
  repeated CompletedStep completed_steps = 8;
  
  // Validation state
  bool email_validated = 9;
  bool profile_completed = 10;
  bool terms_accepted = 11;

  message CompletedStep {
    string step_name = 1;
    string step_description = 2;
    bool passed = 3;
    string result_message = 4;
  }
}
```

#### workflow/flows/user-onboarding-v1/src/main/proto/metisloop/workflows/flows/useronboarding/domain/event.proto
```protobuf
syntax = "proto3";

package metisloop.workflows.flows.useronboarding.domain;

option java_multiple_files = true;

message UserOnboardingEvent {
  oneof event {
    OnboardingStarted onboarding_started = 1;
    EmailValidated email_validated = 2;
    ProfileCompleted profile_completed = 3;
    TermsAccepted terms_accepted = 4;
    OnboardingCompleted onboarding_completed = 99;
  }

  message OnboardingStarted {
    string user_email = 1;
    string user_name = 2;
    string company_name = 3;
    string role = 4;
    bool quick_mode = 5;
  }

  message EmailValidated {
    string user_email = 1;
    bool validation_successful = 2;
    string validation_message = 3;
  }

  message ProfileCompleted {
    string user_name = 1;
    string company_name = 2;
    string role = 3;
  }

  message TermsAccepted {
    string terms_version = 1;
    string accepted_timestamp = 2;
  }

  message OnboardingCompleted {
    string user_email = 1;
    bool successful = 2;
    int32 completed_steps = 3;
  }
}
```

### 6. Flow Domain Implementation (Event Sourcing)

#### workflow/flows/user-onboarding-v1/src/main/kotlin/metisloop/workflows/flows/useronboarding/UserOnboardingDomain.kt
```kotlin
package metisloop.workflows.flows.useronboarding

import metisloop.shared.api.ProtoEnvelope
import metisloop.shared.api.ext.unpack
import metisloop.workflow.domain.Domain
import metisloop.workflow.flows.shared.FlowConst
import metisloop.workflow.flows.shared.FlowDomain
import metisloop.workflows.flows.useronboarding.domain.*

class UserOnboardingDomain :
    FlowDomain<UserOnboardingInput, UserOnboardingAggregate, UserOnboardingEvent> {

    override fun workflowName() = FlowConst.FlowName.USER_ONBOARDING_V1

    override fun unpackInput(envelope: ProtoEnvelope) =
        envelope.unpack(UserOnboardingInput.parser())

    override fun unpackAggregate(envelope: ProtoEnvelope) =
        envelope.unpack(UserOnboardingAggregate.parser())

    override fun unpackEvent(envelope: ProtoEnvelope) =
        envelope.unpack(UserOnboardingEvent.parser())

    override fun createEmptyAggregate(): UserOnboardingAggregate =
        userOnboardingAggregate {}

    override fun applyEvent(
        aggregate: UserOnboardingAggregate,
        event: UserOnboardingEvent,
    ): UserOnboardingAggregate {
        return when {
            event.hasOnboardingStarted() -> apply(aggregate, event.onboardingStarted)
            event.hasEmailValidated() -> apply(aggregate, event.emailValidated)
            event.hasProfileCompleted() -> apply(aggregate, event.profileCompleted)
            event.hasTermsAccepted() -> apply(aggregate, event.termsAccepted)
            event.hasOnboardingCompleted() -> apply(aggregate, event.onboardingCompleted)
            else -> aggregate
        }
    }

    private fun apply(
        aggregate: UserOnboardingAggregate,
        event: UserOnboardingEvent.OnboardingStarted,
    ): UserOnboardingAggregate = userOnboardingAggregate {
        this.userEmail = event.userEmail
        this.userName = event.userName
        this.companyName = event.companyName
        this.role = event.role
        this.quickMode = event.quickMode
        this.currentStepIndex = 0
        this.onboardingComplete = false
        this.emailValidated = false
        this.profileCompleted = false
        this.termsAccepted = false
    }

    private fun apply(
        aggregate: UserOnboardingAggregate,
        event: UserOnboardingEvent.EmailValidated,
    ): UserOnboardingAggregate = aggregate.copy {
        this.emailValidated = event.validationSuccessful
        this.currentStepIndex = 1
        this.completedSteps.add(
            UserOnboardingAggregateKt.completedStep {
                this.stepName = "Email Validation"
                this.stepDescription = "Validate user email address"
                this.passed = event.validationSuccessful
                this.resultMessage = event.validationMessage
            }
        )
    }

    private fun apply(
        aggregate: UserOnboardingAggregate,
        event: UserOnboardingEvent.ProfileCompleted,
    ): UserOnboardingAggregate = aggregate.copy {
        this.userName = event.userName
        this.companyName = event.companyName
        this.role = event.role
        this.profileCompleted = true
        this.currentStepIndex = 2
        this.completedSteps.add(
            UserOnboardingAggregateKt.completedStep {
                this.stepName = "Profile Completion"
                this.stepDescription = "Complete user profile information"
                this.passed = true
                this.resultMessage = "Profile completed successfully"
            }
        )
    }

    private fun apply(
        aggregate: UserOnboardingAggregate,
        event: UserOnboardingEvent.TermsAccepted,
    ): UserOnboardingAggregate = aggregate.copy {
        this.termsAccepted = true
        this.currentStepIndex = 3
        this.completedSteps.add(
            UserOnboardingAggregateKt.completedStep {
                this.stepName = "Terms Acceptance"
                this.stepDescription = "Accept terms and conditions"
                this.passed = true
                this.resultMessage = "Terms accepted: ${event.termsVersion}"
            }
        )
    }

    private fun apply(
        aggregate: UserOnboardingAggregate,
        event: UserOnboardingEvent.OnboardingCompleted,
    ): UserOnboardingAggregate = aggregate.copy {
        this.onboardingComplete = true
    }
}
```

### 7. Workflow Graph Builder (Fluent DSL)

#### workflow/flows/user-onboarding-v1/src/main/kotlin/metisloop/workflows/flows/useronboarding/UserOnboardingBuilder.kt
```kotlin
package metisloop.workflows.flows.useronboarding

import metisloop.workflow.flows.shared.FlowBuilder
import metisloop.workflow.flows.shared.FlowConst
import metisloop.workflow.graph.buildWorkflow
import metisloop.workflows.flows.useronboarding.domain.*
import metisloop.workflows.flows.useronboarding.steps.UserOnboardingSteps

class UserOnboardingBuilder :
    FlowBuilder<UserOnboardingInput, UserOnboardingAggregate, UserOnboardingEvent> {

    override fun name() = FlowConst.FlowName.USER_ONBOARDING_V1

    override fun build() =
        buildWorkflow<
                UserOnboardingInput,
                UserOnboardingAggregate,
                UserOnboardingEvent,
            >()
            .start("initialize") { steps.initialize }
            .step("validate-email") { steps.validateEmail }
            .route({ it.quickMode }) { quickRoute ->
                // Quick onboarding path
                quickRoute.step("accept-terms-quick") { steps.acceptTermsQuick }
            } otherwise { standardRoute ->
                // Standard onboarding path
                standardRoute.step("complete-profile") { steps.completeProfile }
                standardRoute.step("accept-terms") { steps.acceptTerms }
            }
            .finish("complete-onboarding") { steps.completeOnboarding }
            .build()

    private val steps = UserOnboardingSteps()
}

// Extension functions for workflow conditions
internal fun UserOnboardingAggregate.quickMode(): Boolean = this.quickMode

internal fun UserOnboardingAggregate.isEmailValidated(): Boolean = this.emailValidated

internal fun UserOnboardingAggregate.isProfileComplete(): Boolean = this.profileCompleted
```

### 8. Step Implementations

#### workflow/flows/user-onboarding-v1/src/main/kotlin/metisloop/workflows/flows/useronboarding/steps/UserOnboardingSteps.kt
```kotlin
package metisloop.workflows.flows.useronboarding.steps

class UserOnboardingSteps {
    val initialize = InitializeOnboarding()
    val validateEmail = ValidateUserEmail()
    val completeProfile = CompleteUserProfile()
    val acceptTerms = AcceptTerms()
    val acceptTermsQuick = AcceptTermsQuick()
    val completeOnboarding = CompleteOnboarding()
}
```

#### workflow/flows/user-onboarding-v1/src/main/kotlin/metisloop/workflows/flows/useronboarding/steps/InitializeOnboarding.kt
```kotlin
package metisloop.workflows.flows.useronboarding.steps

import metisloop.workflow.graph.verticle.StartNodeVerticle
import metisloop.workflows.flows.useronboarding.domain.*
import metisloop.workflows.flows.useronboarding.domain.UserOnboardingEventKt.onboardingStarted

class InitializeOnboarding :
    StartNodeVerticle<UserOnboardingInput, UserOnboardingEvent>() {

    override fun onStart(input: UserOnboardingInput): List<UserOnboardingEvent> =
        buildList {
            when {
                input.hasStandardOnboarding() -> {
                    val standard = input.standardOnboarding
                    add(
                        userOnboardingEvent {
                            this.onboardingStarted = onboardingStarted {
                                this.userEmail = standard.userEmail
                                this.userName = standard.userName
                                this.companyName = standard.companyName
                                this.role = standard.role
                                this.quickMode = false
                            }
                        }
                    )
                }
                input.hasQuickOnboarding() -> {
                    val quick = input.quickOnboarding
                    add(
                        userOnboardingEvent {
                            this.onboardingStarted = onboardingStarted {
                                this.userEmail = quick.userEmail
                                this.userName = ""
                                this.companyName = ""
                                this.role = ""
                                this.quickMode = true
                            }
                        }
                    )
                }
            }
        }
}
```

#### workflow/flows/user-onboarding-v1/src/main/kotlin/metisloop/workflows/flows/useronboarding/steps/ValidateUserEmail.kt
```kotlin
package metisloop.workflows.flows.useronboarding.steps

import metisloop.workflow.graph.verticle.StepNodeVerticle
import metisloop.workflows.flows.useronboarding.domain.*
import metisloop.workflows.flows.useronboarding.domain.UserOnboardingEventKt.emailValidated

class ValidateUserEmail :
    StepNodeVerticle<UserOnboardingAggregate, UserOnboardingEvent>() {

    override fun onStep(aggregate: UserOnboardingAggregate): List<UserOnboardingEvent> =
        buildList {
            // Simulate email validation logic
            val isValidEmail = aggregate.userEmail.contains("@") && 
                              aggregate.userEmail.contains(".")
            
            add(
                userOnboardingEvent {
                    this.emailValidated = emailValidated {
                        this.userEmail = aggregate.userEmail
                        this.validationSuccessful = isValidEmail
                        this.validationMessage = if (isValidEmail) {
                            "Email validation successful"
                        } else {
                            "Invalid email format"
                        }
                    }
                }
            )
        }
}
```

### 9. Key Workflow Patterns

#### Event Sourcing Pattern
- **Events**: Immutable facts about what happened
- **Aggregate**: Current state rebuilt from events
- **Domain**: Applies events to reconstruct state
- **Copy Functions**: Ensure immutable state updates

#### Fluent Workflow DSL
- **buildWorkflow<INPUT, AGGREGATE, EVENT>()**: Entry point
- **start()**: Required first step (StartNodeVerticle)
- **step()**: Regular workflow step (StepNodeVerticle)
- **route()**: Conditional branching with otherwise clause
- **loop()**: Conditional loops with break conditions
- **parallel()**: Concurrent step execution
- **finish()**: Terminal step

#### Oneof Input Pattern
- **Multiple Entry Points**: Different ways to start the same workflow
- **Type Safety**: Compile-time validation of input handling
- **Extensibility**: Easy to add new initialization modes
- **Pattern Matching**: Use `hasXxx()` methods to handle different inputs

### 10. Essential Workflow Commands

```bash
# Generate protobuf code for workflow
./gradlew :workflow:flows:user-onboarding-v1:generateProto

# Build workflow module
./gradlew :workflow:flows:user-onboarding-v1:build

# Run workflow tests
./gradlew :workflow:flows:user-onboarding-v1:test
```

### 11. Workflow Testing Pattern

```kotlin
class UserOnboardingFlowTest {
    @Test
    fun `should complete standard onboarding flow`() {
        val domain = UserOnboardingDomain()
        val builder = UserOnboardingBuilder()
        val workflow = builder.build()
        
        val input = userOnboardingInput {
            this.standardOnboarding = standardOnboarding {
                this.userEmail = "test@example.com"
                this.userName = "Test User"
                this.companyName = "Test Company"
                this.role = "Developer"
            }
        }
        
        // Test workflow execution logic
        val initialAggregate = domain.createEmptyAggregate()
        // ... test event application and workflow steps
    }
}
```

### 12. Key Architectural Principles

#### Workflow Event Sourcing
- All state changes captured as events
- Aggregate state is rebuilt from event history
- Events are immutable and append-only
- Domain logic isolated in event application

#### Type-Safe Workflow Definition
- Fluent DSL provides compile-time safety
- Generic type parameters enforce consistency
- Builder pattern prevents invalid workflow graphs
- Clear separation of workflow structure and step logic

#### Step Verticle Patterns
- **StartNodeVerticle**: Handles workflow initialization from input
- **StepNodeVerticle**: Processes aggregate state and emits events
- **PromptNodeVerticle**: Handles user input and external interactions
- Event emission drives state transitions

#### Conditional Flow Control
- **Route**: Branch based on aggregate state conditions
- **Loop**: Repeat steps while condition is true
- **Parallel**: Execute multiple steps concurrently
- **Finish**: Terminal step for workflow completion