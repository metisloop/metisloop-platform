# Services Domain Guide

This guide provides detailed instructions for creating and maintaining microservices in the Metisloop platform.

## Service Architecture Overview

Each service follows a consistent three-module architecture:

```
services/{service-name}/
├── api/          # Public interface, proto definitions, client
├── app/          # Service implementation, business logic
└── db/           # Database schema, DAOs, migrations
```

### Service Communication Pattern
- Services communicate via gRPC using Protocol Buffers
- Event-driven architecture using Vert.x event bus for internal routing
- Each service exposes both client APIs and server implementations
- Services are accessed through the Metis gateway for external API calls

## Creating a New Service - Step by Step

### Step 1: API Module (`services/{service}/api/`)

#### 1.1 Proto Definition
Create `src/main/proto/metisloop/services/{service}/api/{service}_service.proto`:

```protobuf
syntax = "proto3";

package metisloop.services.{service}.api;

import "google/protobuf/timestamp.proto";
import "metisloop/shared/proto/types.proto";
import "metisloop/shared/api/types.proto";

option java_multiple_files = true;

service {Service}Service {
  rpc Create{Entity}(Create{Entity}Request) returns (Create{Entity}Response);
  rpc Get{Entity}(Get{Entity}Request) returns (Get{Entity}Response);
  rpc List{Entity}s(List{Entity}sRequest) returns (List{Entity}sResponse);
  rpc Update{Entity}(Update{Entity}Request) returns (Update{Entity}Response);
  rpc Delete{Entity}(Delete{Entity}Request) returns (Delete{Entity}Response);
}

message {Entity} {
  string id = 1;
  string name = 2;
  string description = 3;
  google.protobuf.Timestamp created_at = 4;
  google.protobuf.Timestamp updated_at = 5;
}

message Create{Entity}Request {
  string name = 1;
  string description = 2;
}

message Create{Entity}Response {
  metisloop.shared.api.ResponseStatus status = 1;
  {Entity} {entity} = 2;
}

message Get{Entity}Request {
  string id = 1;
}

message Get{Entity}Response {
  metisloop.shared.api.ResponseStatus status = 1;
  {Entity} {entity} = 2;
}

message List{Entity}sRequest {}

message List{Entity}sResponse {
  metisloop.shared.api.ResponseStatus status = 1;
  repeated {Entity} {entity}s = 2;
}

message Update{Entity}Request {
  string id = 1;
  string name = 2;
  string description = 3;
}

message Update{Entity}Response {
  metisloop.shared.api.ResponseStatus status = 1;
  {Entity} {entity} = 2;
}

message Delete{Entity}Request {
  string id = 1;
}

message Delete{Entity}Response {
  metisloop.shared.api.ResponseStatus status = 1;
}
```

#### 1.2 Service Client
Create `src/main/kotlin/metisloop/services/{service}/api/{Service}ServiceClient.kt`:

```kotlin
package metisloop.services.{service}.api

import io.vertx.core.Vertx
import io.vertx.core.json.JsonObject
import metisloop.shared.proto.client.AppClient

class {Service}ServiceClient(vertx: Vertx, config: JsonObject) : AppClient(vertx) {
    private val channelConfig: JsonObject =
        config.getJsonObject("services").getJsonObject("{service}")

    private val channel =
        createChannel(channelConfig.getString("host"), channelConfig.getInteger("port"))

    private val {service}Service: {Service}ServiceGrpc.{Service}ServiceBlockingStub =
        {Service}ServiceGrpc.newBlockingStub(channel)

    fun create{Entity}(request: Create{Entity}Request): Create{Entity}Response =
        {service}Service.create{Entity}(request)

    fun get{Entity}(request: Get{Entity}Request): Get{Entity}Response =
        {service}Service.get{Entity}(request)

    fun list{Entity}s(request: List{Entity}sRequest): List{Entity}sResponse =
        {service}Service.list{Entity}s(request)

    fun update{Entity}(request: Update{Entity}Request): Update{Entity}Response =
        {service}Service.update{Entity}(request)

    fun delete{Entity}(request: Delete{Entity}Request): Delete{Entity}Response =
        {service}Service.delete{Entity}(request)

    fun service() = {Service}Service(this)
}
```

#### 1.3 Service Wrapper
Create `src/main/kotlin/metisloop/services/{service}/api/{Service}Service.kt`:

```kotlin
package metisloop.services.{service}.api

import metisloop.shared.proto.ext.requireSuccess

class {Service}Service(private val client: {Service}ServiceClient) {

    fun create{Entity}(name: String, description: String): {Entity} {
        val response = client.create{Entity}(
            create{Entity}Request {
                this.name = name
                this.description = description
            }
        )
        response.status.requireSuccess("Create{Entity} failed")
        return response.{entity}
    }

    fun get{Entity}(id: String): {Entity} {
        val response = client.get{Entity}(get{Entity}Request { this.id = id })
        response.status.requireSuccess("Get{Entity} failed")
        return response.{entity}
    }

    fun list{Entity}s(): List<{Entity}> {
        val response = client.list{Entity}s(list{Entity}sRequest {})
        response.status.requireSuccess("List{Entity}s failed")
        return response.{entity}sList
    }

    fun update{Entity}(id: String, name: String, description: String): {Entity} {
        val response = client.update{Entity}(
            update{Entity}Request {
                this.id = id
                this.name = name
                this.description = description
            }
        )
        response.status.requireSuccess("Update{Entity} failed")
        return response.{entity}
    }

    fun delete{Entity}(id: String) {
        val response = client.delete{Entity}(delete{Entity}Request { this.id = id })
        response.status.requireSuccess("Delete{Entity} failed")
    }
}
```

#### 1.4 Build Configuration
Create `build.gradle.kts`:

```kotlin
plugins {
    id("metisloop.enable-protobuf")
}

dependencies {
    api(project(":shared:lib"))
    api(project(":shared:proto"))
}
```

### Step 2: App Module (`services/{service}/app/`)

#### 2.1 Service Constants
Create `src/main/kotlin/metisloop/services/{service}/{Service}Const.kt`:

```kotlin
package metisloop.services.{service}

object {Service}Const {

    object Config {
        const val APP_CONFIG = "{service}_config.json"
    }

    object VerticleAddress {
        const val WRITE_{SERVICE}_ADDRESS = "{service}.write.address"
        const val READ_{SERVICE}_ADDRESS = "{service}.read.address"
    }
}
```

#### 2.2 Main Service Implementation
Create `src/main/kotlin/metisloop/services/{service}/app/api/{Service}Service.kt`:

```kotlin
package metisloop.services.{service}.app.api

import io.vertx.core.eventbus.EventBus
import metisloop.services.{service}.{Service}Const
import metisloop.services.{service}.api.*
import metisloop.shared.lib.verticle.sendAndReceiveSafely
import metisloop.shared.proto.ext.failStatus
import metisloop.shared.proto.status.StatusErrors.INTERNAL_ERROR_STATUS_ERROR

class {Service}Service(val eventBus: EventBus) :
    {Service}ServiceGrpcKt.{Service}ServiceCoroutineImplBase() {

    private val write{Service}Address = {Service}Const.VerticleAddress.WRITE_{SERVICE}_ADDRESS
    private val read{Service}Address = {Service}Const.VerticleAddress.READ_{SERVICE}_ADDRESS

    override suspend fun create{Entity}(request: Create{Entity}Request): Create{Entity}Response =
        sendAndReceiveSafely(
            eventBus,
            write{Service}Address,
            request,
            onError = { error ->
                create{Entity}Response { this.status = failStatus(INTERNAL_ERROR_STATUS_ERROR) }
            },
        )

    override suspend fun get{Entity}(request: Get{Entity}Request): Get{Entity}Response =
        sendAndReceiveSafely(
            eventBus,
            read{Service}Address,
            request,
            onError = { error ->
                get{Entity}Response { this.status = failStatus(INTERNAL_ERROR_STATUS_ERROR) }
            },
        )

    override suspend fun list{Entity}s(request: List{Entity}sRequest): List{Entity}sResponse =
        sendAndReceiveSafely(
            eventBus,
            read{Service}Address,
            request,
            onError = { error ->
                list{Entity}sResponse { this.status = failStatus(INTERNAL_ERROR_STATUS_ERROR) }
            },
        )

    override suspend fun update{Entity}(request: Update{Entity}Request): Update{Entity}Response =
        sendAndReceiveSafely(
            eventBus,
            write{Service}Address,
            request,
            onError = { error ->
                update{Entity}Response { this.status = failStatus(INTERNAL_ERROR_STATUS_ERROR) }
            },
        )

    override suspend fun delete{Entity}(request: Delete{Entity}Request): Delete{Entity}Response =
        sendAndReceiveSafely(
            eventBus,
            write{Service}Address,
            request,
            onError = { error ->
                delete{Entity}Response { this.status = failStatus(INTERNAL_ERROR_STATUS_ERROR) }
            },
        )
}
```

#### 2.3 Write Verticle
Create `src/main/kotlin/metisloop/services/{service}/app/api/{Service}WriteVerticle.kt`:

```kotlin
package metisloop.services.{service}.app.api

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import java.util.*
import metisloop.services.{service}.{Service}Const
import metisloop.services.{service}.api.*
import metisloop.services.{service}.app.db.{Service}DaoFactory
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler
import metisloop.shared.proto.ext.failStatus
import metisloop.shared.proto.ext.successStatus
import metisloop.shared.proto.status.StatusErrors

@Suppress("unused")
class {Service}WriteVerticle(daoFactory: {Service}DaoFactory) : BaseVerticle() {

    private val {service}Dao = daoFactory.create{Service}Dao()

    override fun resolveAddress(config: JsonObject): String {
        return {Service}Const.VerticleAddress.WRITE_{SERVICE}_ADDRESS
    }

    @MessageHandler
    fun onCreate{Entity}Request(message: Message<Create{Entity}Request>) {
        val request = message.body()
        logInfo("Received request to create {entity}: $request")

        val validationError = validateCreate{Entity}Request(request)
        if (validationError != null) {
            logError("Validation failed: $validationError")
            return message.reply(
                create{Entity}Response {
                    this.status = failStatus(StatusErrors.VALIDATION_STATUS_ERROR)
                }
            )
        }

        try {
            val {entity}Id = {service}Dao.insert(
                name = request.name,
                description = request.description
            )

            val {entity} = {service}Dao.findBy{Entity}Id({entity}Id)
                ?: throw IllegalStateException("{Entity} not found after creation")

            message.reply(
                create{Entity}Response {
                    this.status = successStatus()
                    this.{entity} = {Service}Mapper.toProto{Entity}({entity})
                }
            )
        } catch (e: Exception) {
            logError("Error creating {entity}", e)
            message.reply(
                create{Entity}Response {
                    this.status = failStatus(StatusErrors.INTERNAL_ERROR_STATUS_ERROR)
                }
            )
        }
    }

    @MessageHandler
    fun onUpdate{Entity}Request(message: Message<Update{Entity}Request>) {
        val request = message.body()
        logInfo("Received request to update {entity}: $request")

        val validationError = validateUpdate{Entity}Request(request)
        if (validationError != null) {
            logError("Validation failed: $validationError")
            return message.reply(
                update{Entity}Response {
                    this.status = failStatus(StatusErrors.VALIDATION_STATUS_ERROR)
                }
            )
        }

        try {
            val existing = {service}Dao.findBy{Entity}Id(request.id)
            if (existing == null) {
                return message.reply(
                    update{Entity}Response {
                        this.status = failStatus(StatusErrors.NOT_FOUND_STATUS_ERROR)
                    }
                )
            }

            {service}Dao.update(
                id = request.id,
                name = request.name,
                description = request.description
            )

            val updated = {service}Dao.findBy{Entity}Id(request.id)!!

            message.reply(
                update{Entity}Response {
                    this.status = successStatus()
                    this.{entity} = {Service}Mapper.toProto{Entity}(updated)
                }
            )
        } catch (e: Exception) {
            logError("Error updating {entity}", e)
            message.reply(
                update{Entity}Response {
                    this.status = failStatus(StatusErrors.INTERNAL_ERROR_STATUS_ERROR)
                }
            )
        }
    }

    @MessageHandler
    fun onDelete{Entity}Request(message: Message<Delete{Entity}Request>) {
        val request = message.body()
        logInfo("Received request to delete {entity}: $request")

        if (request.id.isBlank()) {
            return message.reply(
                delete{Entity}Response {
                    this.status = failStatus(StatusErrors.VALIDATION_STATUS_ERROR)
                }
            )
        }

        try {
            val existing = {service}Dao.findBy{Entity}Id(request.id)
            if (existing == null) {
                return message.reply(
                    delete{Entity}Response {
                        this.status = failStatus(StatusErrors.NOT_FOUND_STATUS_ERROR)
                    }
                )
            }

            {service}Dao.deleteBy{Entity}Id(request.id)

            message.reply(
                delete{Entity}Response {
                    this.status = successStatus()
                }
            )
        } catch (e: Exception) {
            logError("Error deleting {entity}", e)
            message.reply(
                delete{Entity}Response {
                    this.status = failStatus(StatusErrors.INTERNAL_ERROR_STATUS_ERROR)
                }
            )
        }
    }

    private fun validateCreate{Entity}Request(request: Create{Entity}Request): String? {
        if (request.name.isBlank()) {
            return "Name cannot be empty"
        }
        if (request.description.isBlank()) {
            return "Description cannot be empty"
        }
        return null
    }

    private fun validateUpdate{Entity}Request(request: Update{Entity}Request): String? {
        if (request.id.isBlank()) {
            return "ID cannot be empty"
        }
        if (request.name.isBlank()) {
            return "Name cannot be empty"
        }
        if (request.description.isBlank()) {
            return "Description cannot be empty"
        }
        return null
    }
}
```

#### 2.4 Read Verticle
Create `src/main/kotlin/metisloop/services/{service}/app/api/{Service}ReadVerticle.kt`:

```kotlin
package metisloop.services.{service}.app.api

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.services.{service}.{Service}Const
import metisloop.services.{service}.api.*
import metisloop.services.{service}.app.db.{Service}DaoFactory
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler
import metisloop.shared.proto.ext.failStatus
import metisloop.shared.proto.ext.successStatus
import metisloop.shared.proto.status.StatusErrors

@Suppress("unused")
class {Service}ReadVerticle(daoFactory: {Service}DaoFactory) : BaseVerticle() {

    private val {service}Dao = daoFactory.create{Service}Dao()

    override fun resolveAddress(config: JsonObject): String {
        return {Service}Const.VerticleAddress.READ_{SERVICE}_ADDRESS
    }

    @MessageHandler
    suspend fun onGet{Entity}Request(message: Message<Get{Entity}Request>) {
        val request = message.body()
        logInfo("Received request to get {entity}: $request")

        if (request.id.isBlank()) {
            return message.reply(
                get{Entity}Response {
                    this.status = failStatus(StatusErrors.VALIDATION_STATUS_ERROR)
                }
            )
        }

        try {
            val {entity} = {service}Dao.findBy{Entity}Id(request.id)
            if ({entity} == null) {
                return message.reply(
                    get{Entity}Response {
                        this.status = failStatus(StatusErrors.NOT_FOUND_STATUS_ERROR)
                    }
                )
            }

            message.reply(
                get{Entity}Response {
                    this.status = successStatus()
                    this.{entity} = {Service}Mapper.toProto{Entity}({entity})
                }
            )
        } catch (e: Exception) {
            logError("Error getting {entity}", e)
            message.reply(
                get{Entity}Response {
                    this.status = failStatus(StatusErrors.INTERNAL_ERROR_STATUS_ERROR)
                }
            )
        }
    }

    @MessageHandler
    suspend fun onList{Entity}sRequest(message: Message<List{Entity}sRequest>) {
        val request = message.body()
        logInfo("Received request to list {entity}s: $request")

        try {
            val {entity}Records = {service}Dao.findAll()
            val {entity}s = {entity}Records.map { {Service}Mapper.toProto{Entity}(it) }

            message.reply(
                list{Entity}sResponse {
                    this.status = successStatus()
                    this.{entity}s.addAll({entity}s)
                }
            )
        } catch (e: Exception) {
            logError("Error listing {entity}s", e)
            message.reply(
                list{Entity}sResponse {
                    this.status = failStatus(StatusErrors.INTERNAL_ERROR_STATUS_ERROR)
                }
            )
        }
    }
}
```

#### 2.5 Service App
Create `src/main/kotlin/metisloop/services/{service}/app/{Service}ServiceApp.kt`:

```kotlin
package metisloop.services.{service}.app

import io.vertx.core.Vertx
import io.vertx.core.VertxOptions
import io.vertx.core.json.JsonObject
import metisloop.services.{service}.{Service}Const.Config.APP_CONFIG
import metisloop.services.{service}.app.api.{Service}ReadVerticle
import metisloop.services.{service}.app.api.{Service}Service
import metisloop.services.{service}.app.api.{Service}WriteVerticle
import metisloop.services.{service}.app.db.{Service}DaoFactory
import metisloop.services.{service}.db.{Service}DatabaseConst.SCHEMA_NAME
import metisloop.shared.lib.app.App
import metisloop.shared.lib.app.AppBuilder
import metisloop.shared.lib.app.createEnvConfigStore
import metisloop.shared.lib.app.createFileConfigStore
import metisloop.shared.lib.migration.MigrationConfig
import metisloop.shared.lib.migration.Migration
import org.jooq.DSLContext

class {Service}ServiceApp(vertxOptions: VertxOptions = VertxOptions()) : App(vertxOptions) {

    override fun buildApp(builder: AppBuilder, vertx: Vertx, cfg: JsonObject) {
        // Run database migrations
        val migrationConfig = MigrationConfig.fromJsonObject(cfg)
        Migration.runMigration(migrationConfig, SCHEMA_NAME)

        // Create DAO factory with database context
        val dslContext: DSLContext = builder.createDslContext(cfg)
        val daoFactory = {Service}DaoFactory(dslContext)

        builder.apply {
            addWorker { {Service}ReadVerticle(daoFactory) }
            addWorker { {Service}WriteVerticle(daoFactory) }

            addGrpcService({Service}Service(vertx.eventBus()))
        }
    }
}

fun main() {
    val options: VertxOptions = VertxOptions().setEventLoopPoolSize(5).setWorkerPoolSize(10)
    val app = {Service}ServiceApp(options)
    app.start(createEnvConfigStore(), createFileConfigStore(APP_CONFIG))
}
```

#### 2.6 Service Mapper
Create `src/main/kotlin/metisloop/services/{service}/app/api/{Service}Mapper.kt`:

```kotlin
package metisloop.services.{service}.app.api

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset
import metisloop.services.{service}.api.{entity}
import metisloop.shared.proto.ext.asProtoTimestamp

object {Service}Mapper {

    data class {Entity}Record(
        val {entity}Id: String,
        val name: String,
        val description: String,
        val createdAt: Instant,
        val updatedAt: Instant,
    )

    fun toProto{Entity}(record: {Entity}Record) = {entity} {
        this.id = record.{entity}Id
        this.name = record.name
        this.description = record.description
        this.createdAt = record.createdAt.atOffset(ZoneOffset.UTC).toLocalDateTime().asProtoTimestamp()
        this.updatedAt = record.updatedAt.atOffset(ZoneOffset.UTC).toLocalDateTime().asProtoTimestamp()
    }
}
```

#### 2.7 Build Configuration
Create `build.gradle.kts`:

```kotlin
plugins {
    id("metisloop.app-build")
}

dependencies {
    api(project(":shared:lib"))
    api(project(":services:{service}:api"))
    api(project(":services:{service}:db"))
}

shadowJarConfig {
    mainClass = "metisloop.services.{service}.app.{Service}ServiceAppKt"
}
```

### Step 3: DB Module (`services/{service}/db/`)

#### 3.1 Database Constants
Create `src/main/kotlin/metisloop/services/{service}/db/{Service}DatabaseConst.kt`:

```kotlin
package metisloop.services.{service}.db

object {Service}DatabaseConst {
    const val SCHEMA_NAME = "{service}"
}
```

#### 3.2 DAO Implementation
Create `src/main/kotlin/metisloop/services/{service}/app/db/{Service}Dao.kt`:

```kotlin
package metisloop.services.{service}.app.db

import java.time.Instant
import java.util.*
import metisloop.services.{service}.app.api.{Service}Mapper

/**
 * Placeholder DAO implementation for {Service} service. This provides basic in-memory operations
 * until the actual database schema is implemented.
 *
 * TODO: Replace with actual database operations using jOOQ when schema is ready.
 */
class {Service}Dao {

    // Placeholder data storage - replace with actual database operations
    private val {entity}s = mutableMapOf<String, {Service}Mapper.{Entity}Record>()

    fun findAll(): List<{Service}Mapper.{Entity}Record> {
        // TODO: Implement actual database query
        return {entity}s.values.toList()
    }

    fun findBy{Entity}Id({entity}Id: String): {Service}Mapper.{Entity}Record? {
        // TODO: Implement actual database query
        return {entity}s[{entity}Id]
    }

    fun insert(name: String, description: String): String {
        // TODO: Implement actual database insert
        val {entity}Id = UUID.randomUUID().toString()
        val now = Instant.now()

        val record = {Service}Mapper.{Entity}Record(
            {entity}Id = {entity}Id,
            name = name,
            description = description,
            createdAt = now,
            updatedAt = now,
        )

        {entity}s[{entity}Id] = record
        return {entity}Id
    }

    fun update(id: String, name: String, description: String) {
        // TODO: Implement actual database update
        val existing = {entity}s[id] ?: return
        val updated = existing.copy(
            name = name,
            description = description,
            updatedAt = Instant.now()
        )
        {entity}s[id] = updated
    }

    fun deleteBy{Entity}Id({entity}Id: String) {
        // TODO: Implement actual database delete
        {entity}s.remove({entity}Id)
    }
}
```

#### 3.3 DAO Factory
Create `src/main/kotlin/metisloop/services/{service}/app/db/{Service}DaoFactory.kt`:

```kotlin
package metisloop.services.{service}.app.db

import org.jooq.DSLContext

/**
 * Factory for creating {Service} DAOs.
 *
 * TODO: When actual database schema is implemented, this will use the DSLContext to create DAOs
 *   with proper database connections.
 */
class {Service}DaoFactory(private val dslContext: DSLContext) {

    // For now, we'll use a single shared instance since we're using in-memory storage
    // TODO: Create proper DAO instances that use the dslContext when database is ready
    private val {service}Dao = {Service}Dao()

    fun create{Service}Dao(): {Service}Dao {
        return {service}Dao
    }
}
```

#### 3.4 Database Migration
Create `src/main/resources/db/migration/{service}/V1__{service}_table.sql`:

```sql
-- Create {service} table
CREATE TABLE {entity} (
    {entity}_id UUID PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    description TEXT NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL
);

-- Add indexes for common queries
CREATE INDEX idx_{entity}_name ON {entity}(name);
CREATE INDEX idx_{entity}_created_at ON {entity}(created_at);
```

#### 3.5 Build Configuration
Create `build.gradle.kts`:

```kotlin
plugins {
    id("metisloop.enable-jooq")
}

dependencies {
    api(project(":shared:lib"))
}

jooqConfig {
    schemaName = "{service}"
    migrationLocation = "classpath:db/migration/{service}"
}
```

### Step 4: Integration

#### 4.1 Update settings.gradle.kts
Add to the main `settings.gradle.kts`:

```kotlin
include(":services:{service}:api")
include(":services:{service}:app") 
include(":services:{service}:db")
```

#### 4.2 Add to TestHarness
Update `tests/shared/src/main/kotlin/metisloop/test/shared/TestHarness.kt`:

```kotlin
// Add port constant
const val {SERVICE}_SERVICE_PORT = 8XXX

// Add imports
import metisloop.services.{service}.{Service}Const
import metisloop.services.{service}.api.{Service}ServiceClient
import metisloop.services.{service}.app.{Service}ServiceApp

// Add service startup method
fun start{Service}Service(
    port: Int = {SERVICE}_SERVICE_PORT,
    vararg additionalStores: ConfigStoreOptions,
) =
    {Service}ServiceApp()
        .also { startedApps.add(it) }
        .start(
            createDotEnvConfigStore(),
            createFileConfigStore({Service}Const.Config.APP_CONFIG),
            createJsonConfigStore("""{ "grpc_server": {"port": $port }}"""),
            serviceConfigStore(),
            *additionalStores,
        )

// Add client creation method
fun create{Service}ServiceClient(port: Int = {SERVICE}_SERVICE_PORT): {Service}ServiceClient {
    val (vertx, config) = setupClientVertx(serviceConfigStore("services", "{service}", port))
    return {Service}ServiceClient(vertx, config).also { createdClients.add(it) }
}

// Update service configuration
private fun serviceConfigStore() =
    createJsonConfigStore(
        """
        {
           "services": {
                  "persona": { "host": "localhost", "port": $PERSONA_SERVICE_PORT },
                  "flow": { "host": "localhost", "port": $FLOW_SERVICE_PORT },
                  "model": { "host": "localhost", "port": $MODEL_SERVICE_PORT },
                  "scenario": { "host": "localhost", "port": $SCENARIO_SERVICE_PORT },
                  "{service}": { "host": "localhost", "port": ${SERVICE}_SERVICE_PORT }
           }
        }
    """
    )
```

#### 4.3 Create Sandbox Test
Create `tests/sandbox/src/main/kotlin/metisloop/test/sandbox/services/{Service}ServiceSandbox.kt`:

```kotlin
package metisloop.test.sandbox.services

import metisloop.test.shared.createDbConfigStore
import metisloop.test.shared.testSafely

fun main() = testSafely {
    val dbCredentials = it.startDatabase()

    it.start{Service}Service(
        metisloop.test.shared.{SERVICE}_SERVICE_PORT,
        createDbConfigStore(dbCredentials),
    )

    val service = it.create{Service}ServiceClient().service()

    // Create a test {entity}
    val {entity}Id = service.create{Entity}(
        name = "Test {Entity}",
        description = "A test {entity} for demonstration"
    )
    println("Created {entity} with ID: ${entity}Id")

    // List all {entity}s
    val {entity}s = service.list{Entity}s()
    println("Total {entity}s: ${{entity}s.size}")
    {entity}s.forEach { {entity} ->
        println("{Entity}: ${{entity}.name} (ID: ${{entity}.id})")
    }

    // Get specific {entity}
    val retrieved{Entity} = service.get{Entity}({entity}Id)
    println("Retrieved {entity}: ${{retrieved{Entity}}.name}")

    // Update {entity}
    val updated{Entity} = service.update{Entity}(
        id = {entity}Id,
        name = "Updated Test {Entity}",
        description = "Updated description"
    )
    println("Updated {entity}: ${{updated{Entity}}.name}")

    // Delete {entity}
    service.delete{Entity}({entity}Id)
    println("Deleted {entity}")
}
```

## Key Patterns and Best Practices

### Error Handling
- Always validate input in write verticles
- Use appropriate `StatusErrors` for different error types
- Log errors with context for debugging
- Return meaningful error messages to clients

### Database Integration
- Start with placeholder in-memory implementations
- Use TODO comments to mark where actual database code should go
- Follow jOOQ patterns when implementing real database operations
- Handle database schema evolution with Flyway migrations

### Proto Message Handling
- Use builder DSL syntax with `{}` for clean message construction
- Handle optional fields with `has{Field}()` checks
- Convert timestamps with proper timezone handling
- Use `requireSuccess()` in service wrappers for clean error propagation

### Testing Strategy
- Create comprehensive sandbox tests for all operations
- Test error conditions and edge cases
- Use TestHarness for consistent service lifecycle management
- Verify end-to-end scenarios through the API

### Service Evolution
- Design for backward compatibility in proto definitions
- Version API changes appropriately
- Plan for database schema migrations
- Consider impact on dependent services and gateways