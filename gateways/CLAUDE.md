# Gateway Integration Guide

This guide provides detailed instructions for integrating services with the Metis API gateway to expose them through external APIs.

## Gateway Architecture Overview

The Metis gateway acts as a unified API facade that exposes internal microservices to external clients:

```
gateways/metis/
├── api/          # External API definitions (proto files)
├── app/          # Gateway implementation and routing
│   └── api/      # Service-specific gateway implementations
│       ├── persona/    # Persona service integration
│       ├── scenario/   # Scenario service integration
│       └── {service}/  # New service integrations
```

### Gateway Communication Pattern
- External clients connect to single gateway endpoint (port 8080)
- Gateway validates and routes requests to appropriate internal services
- Gateway handles authentication, rate limiting, and request/response transformation
- Internal services remain isolated and can evolve independently

## Service Integration - Step by Step

### Step 1: Understand the Integration Pattern

Each service integration follows this consistent pattern:

1. **Gateway Proto**: External API definition in `api/src/main/proto/`
2. **Main Gateway**: gRPC service that forwards requests via event bus
3. **Read/Write Verticles**: Convert between gateway and service proto formats
4. **Type Mapping**: Conversion functions between different proto definitions
5. **App Registration**: Wire everything together in `MetisGatewayApp`

### Step 2: Create Gateway Proto Definition

Create `gateways/metis/api/src/main/proto/metisloop/gateways/metis/api/{service}_gateway.proto`:

```protobuf
syntax = "proto3";

package metisloop.gateways.metis.api;

import "google/protobuf/timestamp.proto";
import "metisloop/shared/proto/types.proto";
import "metisloop/shared/api/types.proto";

option java_multiple_files = true;

// External API service definition
service {Service}Gateway {
  rpc Create{Entity}(Create{Entity}Request) returns (Create{Entity}Response);
  rpc Get{Entity}(Get{Entity}Request) returns (Get{Entity}Response);
  rpc List{Entity}s(List{Entity}sRequest) returns (List{Entity}sResponse);
  rpc Update{Entity}(Update{Entity}Request) returns (Update{Entity}Response);
  rpc Delete{Entity}(Delete{Entity}Request) returns (Delete{Entity}Response);
}

// Gateway-specific message definitions (may differ from service definitions)
message {Entity} {
  string id = 1;
  string name = 2;
  string description = 3;
  google.protobuf.Timestamp created_at = 4;
  google.protobuf.Timestamp updated_at = 5;
  
  // Gateway-specific fields that don't exist in service
  string display_name = 6;        // Computed field
  {Entity}Status status = 7;      // Aggregated status
}

enum {Entity}Status {
  {ENTITY}_STATUS_UNSPECIFIED = 0;
  {ENTITY}_STATUS_ACTIVE = 1;
  {ENTITY}_STATUS_INACTIVE = 2;
  {ENTITY}_STATUS_ARCHIVED = 3;
}

message Create{Entity}Request {
  string name = 1;
  string description = 2;
  // Gateway may have additional validation or fields
  bool validate_unique_name = 3;
}

message Create{Entity}Response {
  metisloop.shared.api.ResponseStatus status = 1;
  {Entity} {entity} = 2;
}

message Get{Entity}Request {
  string id = 1;
  // Gateway may support additional lookup methods
  string name = 2;  // Alternative lookup by name
}

message Get{Entity}Response {
  metisloop.shared.api.ResponseStatus status = 1;
  {Entity} {entity} = 2;
}

message List{Entity}sRequest {
  // Gateway may provide more filtering options
  {Entity}Filter filter = 1;
  PaginationRequest pagination = 2;
}

message List{Entity}sResponse {
  metisloop.shared.api.ResponseStatus status = 1;
  repeated {Entity} {entity}s = 2;
  PaginationResponse pagination = 3;
}

message {Entity}Filter {
  optional string name_contains = 1;
  optional {Entity}Status status = 2;
  optional google.protobuf.Timestamp created_after = 3;
  optional google.protobuf.Timestamp created_before = 4;
}

message PaginationRequest {
  int32 page = 1;
  int32 page_size = 2;
  string sort_by = 3;
  bool ascending = 4;
}

message PaginationResponse {
  int32 total_count = 1;
  int32 page_count = 2;
  int32 current_page = 3;
  int32 page_size = 4;
}

message Update{Entity}Request {
  string id = 1;
  string name = 2;
  string description = 3;
  // Gateway may have additional update options
  bool force_update = 4;
}

message Update{Entity}Response {
  metisloop.shared.api.ResponseStatus status = 1;
  {Entity} {entity} = 2;
}

message Delete{Entity}Request {
  string id = 1;
  // Gateway may support soft delete
  bool soft_delete = 2;
}

message Delete{Entity}Response {
  metisloop.shared.api.ResponseStatus status = 1;
  bool was_soft_deleted = 2;
}
```

### Step 3: Update Gateway Constants

Update `gateways/metis/app/src/main/kotlin/metisloop/gateways/metis/MetisConst.kt`:

```kotlin
object MetisConst {
    object Config {
        const val APP_CONFIG = "metis_config.json"
    }

    object VerticleAddress {
        const val WRITE_PERSONA_ADDRESS = "persona.write.address"
        const val READ_PERSONA_ADDRESS = "persona.read.address"
        const val WRITE_SCENARIO_ADDRESS = "scenario.write.address"
        const val READ_SCENARIO_ADDRESS = "scenario.read.address"
        // Add new service addresses
        const val WRITE_{SERVICE}_ADDRESS = "{service}.write.address"
        const val READ_{SERVICE}_ADDRESS = "{service}.read.address"
    }
}
```

### Step 4: Create Main Gateway Service

Create `gateways/metis/app/src/main/kotlin/metisloop/gateways/metis/app/api/{service}/{Service}Gateway.kt`:

```kotlin
package metisloop.gateways.metis.app.api.{service}

import io.vertx.core.eventbus.EventBus
import metisloop.gateways.metis.MetisConst
import metisloop.gateways.metis.api.*
import metisloop.shared.lib.verticle.sendAndReceiveSafely
import metisloop.shared.proto.ext.failStatus
import metisloop.shared.proto.status.StatusErrors.INTERNAL_ERROR_STATUS_ERROR

class {Service}Gateway(val eventBus: EventBus) :
    {Service}GatewayGrpcKt.{Service}GatewayCoroutineImplBase() {

    private val write{Service}Address = MetisConst.VerticleAddress.WRITE_{SERVICE}_ADDRESS
    private val read{Service}Address = MetisConst.VerticleAddress.READ_{SERVICE}_ADDRESS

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

### Step 5: Create Write Gateway Verticle

Create `gateways/metis/app/src/main/kotlin/metisloop/gateways/metis/app/api/{service}/{Service}WriteGateway.kt`:

```kotlin
package metisloop.gateways.metis.app.api.{service}

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.gateways.metis.MetisConst
import metisloop.gateways.metis.api.Create{Entity}Request
import metisloop.gateways.metis.api.Delete{Entity}Request  
import metisloop.gateways.metis.api.Update{Entity}Request
import metisloop.gateways.metis.api.create{Entity}Response
import metisloop.gateways.metis.api.delete{Entity}Response
import metisloop.gateways.metis.api.update{Entity}Response
import metisloop.services.{service}.api.{Service}ServiceClient
import metisloop.services.{service}.api.create{Entity}Request as ServiceCreate{Entity}Request
import metisloop.services.{service}.api.delete{Entity}Request as ServiceDelete{Entity}Request
import metisloop.services.{service}.api.update{Entity}Request as ServiceUpdate{Entity}Request
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class {Service}WriteGateway(private val {service}Client: {Service}ServiceClient) : BaseVerticle() {

    override fun resolveAddress(config: JsonObject): String {
        return MetisConst.VerticleAddress.WRITE_{SERVICE}_ADDRESS
    }

    @MessageHandler
    fun onCreate{Entity}Request(message: Message<Create{Entity}Request>) {
        val request = message.body()
        logInfo("Received request to create {entity}: $request")

        // Apply gateway-specific logic
        val enhancedRequest = enhanceCreateRequest(request)
        
        val serviceRequest = ServiceCreate{Entity}Request.newBuilder()
            .setName(enhancedRequest.name)
            .setDescription(enhancedRequest.description)
            // Map gateway fields to service fields
            .build()

        val response = {service}Client.create{Entity}(serviceRequest)

        message.reply(
            create{Entity}Response {
                this.status = response.status
                if (response.has{Entity}()) {
                    this.{entity} = asGateway{Entity}(response.{entity})
                }
            }
        )
    }

    @MessageHandler
    fun onUpdate{Entity}Request(message: Message<Update{Entity}Request>) {
        val request = message.body()
        logInfo("Received request to update {entity}: $request")

        // Apply gateway-specific validation
        val validationError = validateUpdateRequest(request)
        if (validationError != null) {
            logError("Gateway validation failed: $validationError")
            return message.reply(
                update{Entity}Response {
                    this.status = failStatus(StatusErrors.VALIDATION_STATUS_ERROR)
                }
            )
        }

        val serviceRequest = ServiceUpdate{Entity}Request.newBuilder()
            .setId(request.id)
            .setName(request.name)
            .setDescription(request.description)
            .build()

        val response = {service}Client.update{Entity}(serviceRequest)

        message.reply(
            update{Entity}Response {
                this.status = response.status
                if (response.has{Entity}()) {
                    this.{entity} = asGateway{Entity}(response.{entity})
                }
            }
        )
    }

    @MessageHandler
    fun onDelete{Entity}Request(message: Message<Delete{Entity}Request>) {
        val request = message.body()
        logInfo("Received request to delete {entity}: $request")

        // Handle soft delete if requested
        if (request.softDelete) {
            handleSoftDelete(request, message)
        } else {
            handleHardDelete(request, message)
        }
    }

    private fun enhanceCreateRequest(request: Create{Entity}Request): Create{Entity}Request {
        // Apply gateway-specific enhancements
        // - Add default values
        // - Apply business rules
        // - Validate external constraints
        
        if (request.validateUniqueName) {
            // Check for name uniqueness across the system
            val existingEntities = {service}Client.list{Entity}s(
                metisloop.services.{service}.api.list{Entity}sRequest {}
            )
            val nameExists = existingEntities.{entity}sList.any { it.name == request.name }
            if (nameExists) {
                throw IllegalArgumentException("Name '${request.name}' already exists")
            }
        }
        
        return request
    }

    private fun validateUpdateRequest(request: Update{Entity}Request): String? {
        if (request.forceUpdate) {
            // Skip normal validation rules for force updates
            return null
        }
        
        // Apply gateway-specific validation
        if (request.name.length > 100) {
            return "Name cannot exceed 100 characters"
        }
        
        return null
    }

    private fun handleSoftDelete(request: Delete{Entity}Request, message: Message<Delete{Entity}Request>) {
        // Implement soft delete logic
        // This might involve updating the entity status instead of deleting
        val updateRequest = ServiceUpdate{Entity}Request.newBuilder()
            .setId(request.id)
            .setStatus("ARCHIVED") // Assuming service supports status
            .build()

        try {
            val response = {service}Client.update{Entity}(updateRequest)
            message.reply(
                delete{Entity}Response {
                    this.status = response.status
                    this.wasSoftDeleted = true
                }
            )
        } catch (e: Exception) {
            logError("Soft delete failed", e)
            message.reply(
                delete{Entity}Response {
                    this.status = failStatus(StatusErrors.INTERNAL_ERROR_STATUS_ERROR)
                    this.wasSoftDeleted = false
                }
            )
        }
    }

    private fun handleHardDelete(request: Delete{Entity}Request, message: Message<Delete{Entity}Request>) {
        val serviceRequest = ServiceDelete{Entity}Request.newBuilder()
            .setId(request.id)
            .build()

        val response = {service}Client.delete{Entity}(serviceRequest)

        message.reply(
            delete{Entity}Response {
                this.status = response.status
                this.wasSoftDeleted = false
            }
        )
    }
}
```

### Step 6: Create Read Gateway Verticle

Create `gateways/metis/app/src/main/kotlin/metisloop/gateways/metis/app/api/{service}/{Service}ReadGateway.kt`:

```kotlin
package metisloop.gateways.metis.app.api.{service}

import io.vertx.core.eventbus.Message
import io.vertx.core.json.JsonObject
import metisloop.gateways.metis.MetisConst
import metisloop.gateways.metis.api.Get{Entity}Request
import metisloop.gateways.metis.api.List{Entity}sRequest
import metisloop.gateways.metis.api.get{Entity}Response
import metisloop.gateways.metis.api.list{Entity}sResponse
import metisloop.services.{service}.api.{Service}ServiceClient
import metisloop.services.{service}.api.get{Entity}Request as ServiceGet{Entity}Request
import metisloop.services.{service}.api.list{Entity}sRequest as ServiceList{Entity}sRequest
import metisloop.shared.lib.verticle.BaseVerticle
import metisloop.shared.lib.verticle.MessageHandler

@Suppress("unused")
class {Service}ReadGateway(private val {service}Client: {Service}ServiceClient) : BaseVerticle() {

    override fun resolveAddress(config: JsonObject): String {
        return MetisConst.VerticleAddress.READ_{SERVICE}_ADDRESS
    }

    @MessageHandler
    suspend fun onGet{Entity}Request(message: Message<Get{Entity}Request>) {
        val request = message.body()
        logInfo("Received request to get {entity}: $request")

        try {
            // Handle different lookup methods
            val {entity} = when {
                request.id.isNotBlank() -> {
                    val serviceRequest = ServiceGet{Entity}Request.newBuilder()
                        .setId(request.id)
                        .build()
                    val response = {service}Client.get{Entity}(serviceRequest)
                    if (response.has{Entity}()) response.{entity} else null
                }
                request.name.isNotBlank() -> {
                    findEntityByName(request.name)
                }
                else -> null
            }

            if ({entity} != null) {
                message.reply(
                    get{Entity}Response {
                        this.status = successStatus()
                        this.{entity} = asGateway{Entity}({entity})
                    }
                )
            } else {
                message.reply(
                    get{Entity}Response {
                        this.status = failStatus(StatusErrors.NOT_FOUND_STATUS_ERROR)
                    }
                )
            }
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
            // Apply gateway filtering and pagination
            val serviceRequest = ServiceList{Entity}sRequest.newBuilder()
                // Convert gateway filter to service filter
                .build()

            val serviceResponse = {service}Client.list{Entity}s(serviceRequest)
            
            // Apply gateway-specific processing
            val filteredEntities = applyGatewayFiltering(
                serviceResponse.{entity}sList, 
                request.filter
            )
            
            val paginatedEntities = applyPagination(
                filteredEntities,
                request.pagination
            )

            val gatewayEntities = paginatedEntities.entities.map { asGateway{Entity}(it) }

            message.reply(
                list{Entity}sResponse {
                    this.status = successStatus()
                    this.{entity}s.addAll(gatewayEntities)
                    this.pagination = createPaginationResponse(paginatedEntities)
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

    private fun findEntityByName(name: String): metisloop.services.{service}.api.{Entity}? {
        // Implement name-based lookup
        val allEntities = {service}Client.list{Entity}s(
            ServiceList{Entity}sRequest.newBuilder().build()
        )
        return allEntities.{entity}sList.find { it.name == name }
    }

    private fun applyGatewayFiltering(
        entities: List<metisloop.services.{service}.api.{Entity}>,
        filter: metisloop.gateways.metis.api.{Entity}Filter?
    ): List<metisloop.services.{service}.api.{Entity}> {
        if (filter == null) return entities

        return entities.filter { entity ->
            // Apply name filter
            if (filter.hasNameContains() && !entity.name.contains(filter.nameContains, ignoreCase = true)) {
                return@filter false
            }

            // Apply status filter (may need conversion)
            if (filter.hasStatus()) {
                val entityStatus = determineEntityStatus(entity)
                if (entityStatus != filter.status) {
                    return@filter false
                }
            }

            // Apply date filters
            if (filter.hasCreatedAfter()) {
                if (entity.createdAt.seconds < filter.createdAfter.seconds) {
                    return@filter false
                }
            }

            if (filter.hasCreatedBefore()) {
                if (entity.createdAt.seconds > filter.createdBefore.seconds) {
                    return@filter false
                }
            }

            true
        }
    }

    private fun applyPagination(
        entities: List<metisloop.services.{service}.api.{Entity}>,
        pagination: metisloop.gateways.metis.api.PaginationRequest?
    ): PaginationResult<metisloop.services.{service}.api.{Entity}> {
        if (pagination == null) {
            return PaginationResult(entities, entities.size, 1, entities.size)
        }

        val totalCount = entities.size
        val pageSize = if (pagination.pageSize > 0) pagination.pageSize else 20
        val page = if (pagination.page > 0) pagination.page else 1
        val pageCount = (totalCount + pageSize - 1) / pageSize

        // Apply sorting
        val sortedEntities = when (pagination.sortBy) {
            "name" -> if (pagination.ascending) entities.sortedBy { it.name } else entities.sortedByDescending { it.name }
            "created_at" -> if (pagination.ascending) entities.sortedBy { it.createdAt.seconds } else entities.sortedByDescending { it.createdAt.seconds }
            else -> entities
        }

        // Apply pagination
        val startIndex = (page - 1) * pageSize
        val endIndex = minOf(startIndex + pageSize, totalCount)
        val pageEntities = if (startIndex < totalCount) sortedEntities.subList(startIndex, endIndex) else emptyList()

        return PaginationResult(pageEntities, totalCount, page, pageSize)
    }

    private fun createPaginationResponse(result: PaginationResult<*>) =
        metisloop.gateways.metis.api.PaginationResponse.newBuilder()
            .setTotalCount(result.totalCount)
            .setPageCount((result.totalCount + result.pageSize - 1) / result.pageSize)
            .setCurrentPage(result.currentPage)
            .setPageSize(result.pageSize)
            .build()

    private fun determineEntityStatus(entity: metisloop.services.{service}.api.{Entity}): metisloop.gateways.metis.api.{Entity}Status {
        // Implement logic to determine entity status based on service entity
        // This might involve checking entity fields, timestamps, related data, etc.
        return metisloop.gateways.metis.api.{Entity}Status.{ENTITY}_STATUS_ACTIVE
    }

    private data class PaginationResult<T>(
        val entities: List<T>,
        val totalCount: Int,
        val currentPage: Int,
        val pageSize: Int
    )
}
```

### Step 7: Create Type Mapping Functions

Create `gateways/metis/app/src/main/kotlin/metisloop/gateways/metis/app/api/{service}/{Service}Mapping.kt`:

```kotlin
package metisloop.gateways.metis.app.api.{service}

import metisloop.gateways.metis.api.{entity}
import metisloop.gateways.metis.api.{Entity}Status
import metisloop.services.{service}.api.{Entity} as Service{Entity}

fun asGateway{Entity}({entity}: Service{Entity}) = {entity} {
    this.id = {entity}.id
    this.name = {entity}.name
    this.description = {entity}.description
    this.createdAt = {entity}.createdAt
    this.updatedAt = {entity}.updatedAt
    
    // Add gateway-specific fields
    this.displayName = generateDisplayName({entity})
    this.status = determineGatewayStatus({entity})
}

private fun generateDisplayName({entity}: Service{Entity}): String {
    // Create a user-friendly display name
    return if ({entity}.description.isNotBlank()) {
        "${{entity}.name} - ${{entity}.description.take(50)}${if ({entity}.description.length > 50) "..." else ""}"
    } else {
        {entity}.name
    }
}

private fun determineGatewayStatus({entity}: Service{Entity}): {Entity}Status {
    // Determine status based on service entity properties
    // This is where you can implement complex business logic
    
    // Example logic based on entity state
    return when {
        {entity}.name.startsWith("ARCHIVED_") -> {Entity}Status.{ENTITY}_STATUS_ARCHIVED
        {entity}.description.contains("inactive", ignoreCase = true) -> {Entity}Status.{ENTITY}_STATUS_INACTIVE
        else -> {Entity}Status.{ENTITY}_STATUS_ACTIVE
    }
}

// Additional mapping functions for complex types
fun asGatewayFilter(filter: metisloop.gateways.metis.api.{Entity}Filter?): metisloop.services.{service}.api.{Entity}Filter? {
    if (filter == null) return null
    
    return metisloop.services.{service}.api.{Entity}Filter.newBuilder()
        .apply {
            if (filter.hasNameContains()) {
                setNameContains(filter.nameContains)
            }
            // Convert gateway-specific filters to service filters
        }
        .build()
}

fun asServiceStatus(status: {Entity}Status): String {
    // Convert gateway status to service representation
    return when (status) {
        {Entity}Status.{ENTITY}_STATUS_ACTIVE -> "ACTIVE"
        {Entity}Status.{ENTITY}_STATUS_INACTIVE -> "INACTIVE"
        {Entity}Status.{ENTITY}_STATUS_ARCHIVED -> "ARCHIVED"
        else -> "UNKNOWN"
    }
}
```

### Step 8: Update Build Dependencies

Update `gateways/metis/app/build.gradle.kts`:

```kotlin
plugins {
    id("metisloop.app-build")
}

dependencies {
    api(project(":shared:lib"))

    // APIs
    api(project(":shared:proto"))
    api(project(":services:persona:api"))
    api(project(":services:scenario:api"))
    api(project(":services:{service}:api"))  // Add new service dependency
    api(project(":gateways:metis:api"))
}

shadowJarConfig {
    mainClass = "metisloop.gateways.metis.app.MetisGatewayAppKt"
}
```

### Step 9: Register with Gateway App

Update `gateways/metis/app/src/main/kotlin/metisloop/gateways/metis/app/MetisGatewayApp.kt`:

```kotlin
class MetisGatewayApp(vertxOptions: VertxOptions = VertxOptions()) : App(vertxOptions) {

    override fun buildApp(builder: AppBuilder, vertx: Vertx, cfg: JsonObject) {
        val personaClient = PersonaServiceClient(vertx, cfg)
        val scenarioClient = ScenarioServiceClient(vertx, cfg)
        val {service}Client = {Service}ServiceClient(vertx, cfg)  // Add new service client
        
        builder.apply {
            // Existing verticles
            addWorker { PersonaReadGateway(personaClient) }
            addWorker { PersonaWriteGateway(personaClient) }
            addWorker { ScenarioReadGateway(scenarioClient) }
            addWorker { ScenarioWriteGateway(scenarioClient) }
            
            // New service verticles
            addWorker { {Service}ReadGateway({service}Client) }
            addWorker { {Service}WriteGateway({service}Client) }

            // Gateway services
            addGrpcService(PersonaGateway(vertx.eventBus()))
            addGrpcService(ScenarioGateway(vertx.eventBus()))
            addGrpcService({Service}Gateway(vertx.eventBus()))  // Add new gateway service
        }
    }
}
```

### Step 10: Testing Integration

#### 10.1 Update Test Harness
Update `tests/shared/src/main/kotlin/metisloop/test/shared/TestHarness.kt`:

```kotlin
// Add gateway client creation method
fun createMetisGateway{Service}Client(port: Int = METIS_GATEWAY_PORT): Metis{Service}Client {
    val (vertx, config) = setupClientVertx(serviceConfigStore("gateways", "metis", port))
    return Metis{Service}Client(vertx, config).also { createdClients.add(it) }
}
```

#### 10.2 Create Integration Test
Create `tests/integration/src/test/kotlin/metisloop/tests/integration/{service}/{Service}GatewayIntegrationTest.kt`:

```kotlin
package metisloop.tests.integration.{service}

import kotlinx.coroutines.test.runTest
import metisloop.gateways.metis.api.*
import metisloop.test.shared.createDbConfigStore
import metisloop.test.shared.testSafely
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class {Service}GatewayIntegrationTest {

    @Test
    fun `test create and retrieve {entity} through gateway`() = runTest {
        testSafely { harness ->
            val dbCredentials = harness.startDatabase()
            
            // Start service and gateway
            harness.start{Service}Service(createDbConfigStore(dbCredentials))
            harness.startMetisGateway()
            
            val gatewayClient = harness.createMetisGateway{Service}Client()
            
            // Create entity through gateway
            val createRequest = Create{Entity}Request.newBuilder()
                .setName("Test {Entity} via Gateway")
                .setDescription("Testing gateway integration")
                .setValidateUniqueName(true)
                .build()
                
            val createResponse = gatewayClient.create{Entity}(createRequest)
            
            assertTrue(createResponse.status.successful)
            assertNotNull(createResponse.{entity})
            assertEquals("Test {Entity} via Gateway", createResponse.{entity}.name)
            assertNotNull(createResponse.{entity}.displayName)
            assertEquals({Entity}Status.{ENTITY}_STATUS_ACTIVE, createResponse.{entity}.status)
            
            // Retrieve through gateway
            val getRequest = Get{Entity}Request.newBuilder()
                .setId(createResponse.{entity}.id)
                .build()
                
            val getResponse = gatewayClient.get{Entity}(getRequest)
            
            assertTrue(getResponse.status.successful)
            assertNotNull(getResponse.{entity})
            assertEquals(createResponse.{entity}.id, getResponse.{entity}.id)
            assertEquals(createResponse.{entity}.displayName, getResponse.{entity}.displayName)
        }
    }
    
    @Test
    fun `test list {entity}s with filtering and pagination`() = runTest {
        testSafely { harness ->
            val dbCredentials = harness.startDatabase()
            harness.start{Service}Service(createDbConfigStore(dbCredentials))
            harness.startMetisGateway()
            
            val gatewayClient = harness.createMetisGateway{Service}Client()
            
            // Create multiple entities
            repeat(5) { i ->
                val createRequest = Create{Entity}Request.newBuilder()
                    .setName("Test {Entity} $i")
                    .setDescription("Description for entity $i")
                    .build()
                    
                gatewayClient.create{Entity}(createRequest)
            }
            
            // Test listing with filter
            val listRequest = List{Entity}sRequest.newBuilder()
                .setFilter({Entity}Filter.newBuilder()
                    .setNameContains("Test")
                    .setStatus({Entity}Status.{ENTITY}_STATUS_ACTIVE)
                    .build())
                .setPagination(PaginationRequest.newBuilder()
                    .setPage(1)
                    .setPageSize(3)
                    .setSortBy("name")
                    .setAscending(true)
                    .build())
                .build()
                
            val listResponse = gatewayClient.list{Entity}s(listRequest)
            
            assertTrue(listResponse.status.successful)
            assertEquals(3, listResponse.{entity}sCount)
            assertEquals(5, listResponse.pagination.totalCount)
            assertEquals(2, listResponse.pagination.pageCount)
            
            // Verify sorting
            val names = listResponse.{entity}sList.map { it.name }
            assertEquals(names, names.sorted())
        }
    }
    
    @Test
    fun `test soft delete functionality`() = runTest {
        testSafely { harness ->
            val dbCredentials = harness.startDatabase()
            harness.start{Service}Service(createDbConfigStore(dbCredentials))
            harness.startMetisGateway()
            
            val gatewayClient = harness.createMetisGateway{Service}Client()
            
            // Create entity
            val createResponse = gatewayClient.create{Entity}(
                Create{Entity}Request.newBuilder()
                    .setName("Entity to Delete")
                    .setDescription("Will be soft deleted")
                    .build()
            )
            
            // Soft delete
            val deleteRequest = Delete{Entity}Request.newBuilder()
                .setId(createResponse.{entity}.id)
                .setSoftDelete(true)
                .build()
                
            val deleteResponse = gatewayClient.delete{Entity}(deleteRequest)
            
            assertTrue(deleteResponse.status.successful)
            assertTrue(deleteResponse.wasSoftDeleted)
            
            // Verify entity still exists but is archived
            val getResponse = gatewayClient.get{Entity}(
                Get{Entity}Request.newBuilder()
                    .setId(createResponse.{entity}.id)
                    .build()
            )
            
            assertTrue(getResponse.status.successful)
            assertEquals({Entity}Status.{ENTITY}_STATUS_ARCHIVED, getResponse.{entity}.status)
        }
    }
}
```

## Advanced Gateway Patterns

### Request/Response Transformation
```kotlin
// Transform requests to add gateway-specific data
private fun enhanceRequest(request: GatewayRequest): ServiceRequest {
    return ServiceRequest.newBuilder()
        .setData(request.data)
        .setMetadata(ServiceMetadata.newBuilder()
            .setGatewayVersion("1.0.0")
            .setRequestId(UUID.randomUUID().toString())
            .setTimestamp(System.currentTimeMillis())
            .build())
        .build()
}

// Transform responses to add computed fields
private fun enhanceResponse(serviceResponse: ServiceResponse): GatewayResponse {
    return GatewayResponse.newBuilder()
        .setData(serviceResponse.data)
        .setDisplayData(computeDisplayData(serviceResponse.data))
        .setStats(computeStats(serviceResponse.data))
        .build()
}
```

### Authentication and Authorization
```kotlin
@MessageHandler
fun onSecureRequest(message: Message<SecureRequest>) {
    val authHeader = message.headers().get("Authorization")
    if (!validateAuth(authHeader)) {
        return message.reply(
            SecureResponse {
                this.status = failStatus(StatusErrors.UNAUTHORIZED_STATUS_ERROR)
            }
        )
    }
    
    val userContext = extractUserContext(authHeader)
    if (!isAuthorized(userContext, "READ_{ENTITY}")) {
        return message.reply(
            SecureResponse {
                this.status = failStatus(StatusErrors.FORBIDDEN_STATUS_ERROR)
            }
        )
    }
    
    // Proceed with request...
}
```

### Rate Limiting
```kotlin
private val rateLimiter = RateLimiter(
    maxRequestsPerMinute = 100,
    windowSizeMs = 60_000
)

@MessageHandler
fun onRateLimitedRequest(message: Message<Request>) {
    val clientId = extractClientId(message)
    if (!rateLimiter.allow(clientId)) {
        return message.reply(
            Response {
                this.status = failStatus(StatusErrors.RATE_LIMITED_STATUS_ERROR)
            }
        )
    }
    
    // Process request...
}
```

### Circuit Breaker Pattern
```kotlin
private val circuitBreaker = CircuitBreaker(
    failureThreshold = 5,
    recoveryTimeMs = 30_000
)

@MessageHandler
fun onReliableRequest(message: Message<Request>) {
    circuitBreaker.execute(
        operation = {
            val response = serviceClient.processRequest(request)
            message.reply(response)
        },
        onFailure = {
            message.reply(
                Response {
                    this.status = failStatus(StatusErrors.SERVICE_UNAVAILABLE_STATUS_ERROR)
                }
            )
        }
    )
}
```

## Best Practices

### Gateway Design
- Keep gateway proto definitions stable - they are your external API contract
- Add new fields as optional to maintain backward compatibility
- Use semantic versioning for breaking changes
- Design for future extensibility with reserved field numbers

### Performance Optimization
- Implement proper connection pooling for service clients
- Use async/non-blocking operations throughout the pipeline
- Cache frequently accessed data with appropriate TTLs
- Monitor and optimize request/response transformation overhead

### Error Handling
- Provide meaningful error messages to external clients
- Map internal service errors to appropriate gateway errors
- Implement proper logging and monitoring for debugging
- Handle partial failures gracefully in multi-service operations

### Security Considerations
- Validate all external inputs thoroughly
- Implement proper authentication and authorization
- Use HTTPS/TLS for all external communications
- Sanitize error messages to avoid information leakage

### Testing Strategy
- Test all gateway transformations thoroughly
- Verify error handling and edge cases
- Test authentication and authorization flows
- Perform load testing to validate performance characteristics
- Test backward compatibility when evolving APIs