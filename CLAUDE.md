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