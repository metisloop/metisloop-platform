# Gateway Integration Guide

## Architecture

Metis gateway provides unified external API facade for internal microservices:

```
gateways/metis/
├── api/          # External API proto definitions
├── app/          # Gateway implementation and routing
│   └── api/      # Service-specific integrations
│       ├── persona/    # Persona gateway implementation
│       ├── scenario/   # Scenario gateway implementation
│       └── {service}/  # New service integrations
```

## Integration Pattern

Each service follows consistent pattern:

1. **Gateway Proto**: External API definition in `api/src/main/proto/`
2. **Main Gateway**: gRPC service forwarding via event bus
3. **Read/Write Verticles**: Proto format conversion between gateway and service
4. **Type Mapping**: Conversion functions for different proto types
5. **App Registration**: Wire components in `MetisGatewayApp`

## Creating Service Integration

### 1. Gateway Proto Definition

Create `gateways/metis/api/src/main/proto/metisloop/gateways/metis/api/{service}_gateway.proto`:

```protobuf
service {Service}Gateway {
  rpc Create{Entity}(Create{Entity}Request) returns (Create{Entity}Response);
  rpc Get{Entity}(Get{Entity}Request) returns (Get{Entity}Response);
  rpc List{Entity}s(List{Entity}sRequest) returns (List{Entity}sResponse);
}

message {Entity} {
  string id = 1;
  string name = 2;
  string display_name = 3;        // Gateway-specific computed field
  {Entity}Status status = 4;      // Gateway-specific status
}
```

### 2. Update Constants

Add service addresses to `MetisConst.kt`:
```kotlin
const val WRITE_{SERVICE}_ADDRESS = "{service}.write.address"
const val READ_{SERVICE}_ADDRESS = "{service}.read.address"
```

### 3. Main Gateway Service

```kotlin
class {Service}Gateway(val eventBus: EventBus) :
    {Service}GatewayGrpcKt.{Service}GatewayCoroutineImplBase() {

    override suspend fun create{Entity}(request: Create{Entity}Request) =
        sendAndReceiveSafely(eventBus, write{Service}Address, request)
}
```

### 4. Write Gateway Verticle

```kotlin
class {Service}WriteGateway(private val {service}Client: {Service}ServiceClient) : BaseVerticle() {

    @MessageHandler
    fun onCreate{Entity}Request(message: Message<Create{Entity}Request>) {
        val serviceRequest = convertToServiceRequest(message.body())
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
}
```

### 5. Read Gateway Verticle

```kotlin
class {Service}ReadGateway(private val {service}Client: {Service}ServiceClient) : BaseVerticle() {

    @MessageHandler
    suspend fun onGet{Entity}Request(message: Message<Get{Entity}Request>) {
        val serviceRequest = convertToServiceRequest(message.body())
        val response = {service}Client.get{Entity}(serviceRequest)
        
        message.reply(
            get{Entity}Response {
                this.status = response.status
                if (response.has{Entity}()) {
                    this.{entity} = asGateway{Entity}(response.{entity})
                }
            }
        )
    }
}
```

### 6. Type Mapping Functions

```kotlin
fun asGateway{Entity}({entity}: Service{Entity}) = {entity} {
    this.id = {entity}.id
    this.name = {entity}.name
    this.displayName = generateDisplayName({entity})
    this.status = determineGatewayStatus({entity})
}

private fun generateDisplayName({entity}: Service{Entity}): String {
    return if ({entity}.description.isNotBlank()) {
        "${{entity}.name} - ${{entity}.description.take(50)}"
    } else {
        {entity}.name
    }
}
```

### 7. App Registration

Update `MetisGatewayApp.kt`:
```kotlin
val {service}Client = {Service}ServiceClient(vertx, cfg)

builder.apply {
    addWorker { {Service}ReadGateway({service}Client) }
    addWorker { {Service}WriteGateway({service}Client) }
    addGrpcService({Service}Gateway(vertx.eventBus()))
}
```

### 8. Build Dependencies

Add to `gateways/metis/app/build.gradle.kts`:
```kotlin
api(project(":services:{service}:api"))
```

### 9. Testing

Add to TestHarness:
```kotlin
fun createMetisGateway{Service}Client(): Metis{Service}Client {
    val (vertx, config) = setupClientVertx(serviceConfigStore("gateways", "metis", port))
    return Metis{Service}Client(vertx, config).also { createdClients.add(it) }
}
```

## Key Patterns

- Use `sendAndReceiveSafely` for event bus communication
- Convert between gateway and service proto formats in verticles
- Add gateway-specific computed fields (display_name, status)
- Handle filtering and pagination in read verticles
- Implement proper error handling with status codes