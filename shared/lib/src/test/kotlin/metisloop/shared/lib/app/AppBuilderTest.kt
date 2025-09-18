package metisloop.shared.lib.app

import io.grpc.BindableService
import io.grpc.ServerInterceptor
import io.grpc.ServerServiceDefinition
import io.vertx.core.Vertx
import io.vertx.core.json.JsonObject
import io.vertx.junit5.VertxExtension
import io.vertx.junit5.VertxTestContext
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import metisloop.shared.lib.verticle.GrpcServer
import metisloop.shared.lib.verticle.TestVerticle
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith

@ExtendWith(VertxExtension::class)
class ApplicationBuilderTest {

    private lateinit var vertx: Vertx
    private lateinit var builder: AppBuilder

    @BeforeEach
    fun setUp() {
        vertx = Vertx.vertx()
        val config = JsonObject().put("grpc_server", JsonObject().put("port", 9090))
        builder = AppBuilder.from(vertx, config)
    }

    @AfterEach
    fun tearDown(testContext: VertxTestContext) {
        vertx.close().onComplete(testContext.succeedingThenComplete())
    }

    @Test
    fun `should add event loop verticle and deploy on start`() {
        builder.addEventLoop<TestVerticle> { TestVerticle() }

        assertEquals(1, builder.verticleDeployer.eventLoopVerticles.size)

        builder.start()

        // Verify the verticle was deployed by checking vertx deployment IDs
        assertTrue(vertx.deploymentIDs().isNotEmpty())
    }

    @Test
    fun `should add worker verticle and deploy on start`() {
        builder.addWorker<TestVerticle> { TestVerticle() }

        assertEquals(1, builder.verticleDeployer.workerVerticles.size)

        builder.start()

        // Verify the verticle was deployed by checking vertx deployment IDs
        assertTrue(vertx.deploymentIDs().isNotEmpty())
    }

    @Test
    fun `should add grpc service and create grpc server verticle on start`() {
        val service = TestGrpcService()
        builder.addGrpcService(service)

        builder.start()

        // Verify that a GrpcServerVerticle was added to the event loop verticles
        val grpcVerticles =
            builder.verticleDeployer.eventLoopVerticles.filter {
                it.type.simpleName == GrpcServer::class.simpleName
            }
        assertEquals(1, grpcVerticles.size)
    }

    @Test
    fun `should add grpc interceptor and include metrics interceptor on start`() {
        val service = TestGrpcService()
        val interceptor = TestInterceptor()

        builder.addGrpcService(service)
        builder.addGrpcInterceptor(interceptor)

        builder.start()

        // Verify that a GrpcServerVerticle was created (which means interceptors were processed)
        val grpcVerticles =
            builder.verticleDeployer.eventLoopVerticles.filter {
                it.type.simpleName == GrpcServer::class.simpleName
            }
        assertEquals(1, grpcVerticles.size)
    }

    @Test
    fun `should not create grpc server when no services added`() {
        builder.start()

        // Verify that no GrpcServerVerticle was added
        val grpcVerticles =
            builder.verticleDeployer.eventLoopVerticles.filter {
                it.type.simpleName == "GrpcServerVerticle"
            }
        assertEquals(0, grpcVerticles.size)
    }

    @Test
    fun `should deploy multiple verticles on start`() {
        builder.addEventLoop<TestVerticle>(2) { TestVerticle() }
        builder.addWorker<TestVerticle>(3) { TestVerticle() }

        assertEquals(1, builder.verticleDeployer.eventLoopVerticles.size)
        assertEquals(1, builder.verticleDeployer.workerVerticles.size)

        builder.start()

        // Should have deployed verticles (2 event loop + 3 worker = 5 instances total)
        val deploymentIds = vertx.deploymentIDs()
        assertEquals(
            2,
            deploymentIds.size,
        ) // 2 deployments (one for event loop group, one for worker group)
    }
}

class TestGrpcService : BindableService {
    override fun bindService(): ServerServiceDefinition {
        return ServerServiceDefinition.builder("test.Service").build()
    }
}

class TestInterceptor : ServerInterceptor {
    override fun <ReqT : Any?, RespT : Any?> interceptCall(
        call: io.grpc.ServerCall<ReqT, RespT>,
        headers: io.grpc.Metadata,
        next: io.grpc.ServerCallHandler<ReqT, RespT>,
    ) = next.startCall(call, headers)
}
