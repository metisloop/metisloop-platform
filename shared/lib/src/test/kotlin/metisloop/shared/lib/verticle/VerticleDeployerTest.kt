package metisloop.shared.lib.verticle

import io.vertx.core.Vertx
import io.vertx.core.json.JsonObject
import io.vertx.junit5.VertxExtension
import io.vertx.junit5.VertxTestContext
import io.vertx.kotlin.coroutines.CoroutineVerticle
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import metisloop.shared.lib.TestFixtures
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith

@ExtendWith(VertxExtension::class)
class VerticleDeployerTest {

    private lateinit var vertx: Vertx
    private lateinit var deployer: VerticleDeployer

    @BeforeEach
    fun setUp() {
        vertx = Vertx.vertx()
        deployer = VerticleDeployer(vertx)
    }

    @AfterEach
    fun tearDown(testContext: VertxTestContext) {
        vertx.close().onComplete(testContext.succeedingThenComplete())
    }

    @Test
    fun `should create deployer with default config`() {
        val defaultDeployer = VerticleDeployer(vertx)
        assertEquals(JsonObject(), defaultDeployer.defaultConfig)
    }

    @Test
    fun `should create deployer with custom config`() {
        val customConfig = TestFixtures.createTestConfig()
        val configDeployer = VerticleDeployer(vertx, customConfig)
        assertEquals(customConfig, configDeployer.defaultConfig)
    }

    @Test
    fun `should add event loop verticle with default parameters`() {
        deployer.addEventLoop<TestVerticle> { TestVerticle() }

        assertEquals(1, deployer.eventLoopVerticles.size)
        val deployment = deployer.eventLoopVerticles[0]
        assertEquals(TestVerticle::class, deployment.type)
        assertEquals(1, deployment.count)
        assertEquals(deployer.defaultConfig, deployment.config)
    }

    @Test
    fun `should add event loop verticle with custom parameters`() {
        val customConfig = TestFixtures.createMinimalConfig()
        val instances = 3

        deployer.addEventLoop<TestVerticle>(instances, customConfig) { TestVerticle() }

        assertEquals(1, deployer.eventLoopVerticles.size)
        val deployment = deployer.eventLoopVerticles[0]
        assertEquals(TestVerticle::class, deployment.type)
        assertEquals(instances, deployment.count)
        assertEquals(customConfig, deployment.config)
    }

    @Test
    fun `should add worker verticle with default parameters`() {
        deployer.addWorker<TestVerticle> { TestVerticle() }

        assertEquals(1, deployer.workerVerticles.size)
        val deployment = deployer.workerVerticles[0]
        assertEquals(TestVerticle::class, deployment.type)
        assertEquals(1, deployment.count)
        assertEquals(deployer.defaultConfig, deployment.config)
    }

    @Test
    fun `should add worker verticle with custom parameters`() {
        val customConfig = TestFixtures.createMinimalConfig()
        val instances = 2

        deployer.addWorker<TestVerticle>(instances, customConfig) { TestVerticle() }

        assertEquals(1, deployer.workerVerticles.size)
        val deployment = deployer.workerVerticles[0]
        assertEquals(TestVerticle::class, deployment.type)
        assertEquals(instances, deployment.count)
        assertEquals(customConfig, deployment.config)
    }

    @Test
    fun `should add multiple verticles of different types`() {
        deployer.addEventLoop<TestVerticle> { TestVerticle() }
        deployer.addEventLoop<AnotherTestVerticle> { AnotherTestVerticle() }
        deployer.addWorker<TestVerticle> { TestVerticle() }

        assertEquals(2, deployer.eventLoopVerticles.size)
        assertEquals(1, deployer.workerVerticles.size)

        assertTrue(deployer.eventLoopVerticles.any { it.type == TestVerticle::class })
        assertTrue(deployer.eventLoopVerticles.any { it.type == AnotherTestVerticle::class })
        assertTrue(deployer.workerVerticles.any { it.type == TestVerticle::class })
    }

    @Test
    fun `should deploy all verticles successfully`() = runBlocking {
        deployer.addEventLoop<TestVerticle> { TestVerticle() }
        deployer.addWorker<TestVerticle> { TestVerticle() }

        val deployedVerticles = deployer.deployAll()

        assertEquals(2, deployedVerticles.deployedIds().size)
        assertTrue(deployedVerticles.deployedIds().all { it.isNotEmpty() })

        // Verify all deployment IDs are registered with Vertx
        val vertxDeployments = vertx.deploymentIDs()
        assertTrue(deployedVerticles.deployedIds().all { id -> vertxDeployments.contains(id) })
    }

    @Test
    fun `should deploy multiple instances of same verticle`() = runBlocking {
        val instances = 3
        deployer.addEventLoop<TestVerticle>(instances) { TestVerticle() }

        val deployedVerticles = deployer.deployAll()

        assertEquals(
            1,
            deployedVerticles.deployedIds().size,
        ) // One deployment with multiple instances
        assertTrue(deployedVerticles.deployedIds().all { it.isNotEmpty() })
    }

    @Test
    fun `should handle deployment with custom configuration`() = runBlocking {
        val customConfig = JsonObject().put("custom", "value")
        deployer.addEventLoop<ConfigurableTestVerticle>(1, customConfig) {
            ConfigurableTestVerticle()
        }

        val deployedVerticles = deployer.deployAll()

        assertEquals(1, deployedVerticles.deployedIds().size)
        assertTrue(deployedVerticles.deployedIds().all { it.isNotEmpty() })
    }

    @Test
    fun `should handle empty deployment list`() = runBlocking {
        val deployedVerticles = deployer.deployAll()

        assertEquals(0, deployedVerticles.deployedIds().size)
    }

    @Test
    fun `should handle failing verticle deployment gracefully`() = runBlocking {
        deployer.addEventLoop<FailingVerticle> { FailingVerticle() }
        deployer.addEventLoop<TestVerticle> { TestVerticle() }

        val deployedVerticles = deployer.deployAll()

        // Should contain only the successful deployment
        assertEquals(1, deployedVerticles.deployedIds().size)
        assertTrue(deployedVerticles.deployedIds().all { it.isNotEmpty() })
    }

    @Test
    fun `should return builder pattern for chaining`() {
        val result =
            deployer
                .addEventLoop<TestVerticle> { TestVerticle() }
                .addWorker<TestVerticle> { TestVerticle() }

        assertEquals(deployer, result)
        assertEquals(1, deployer.eventLoopVerticles.size)
        assertEquals(1, deployer.workerVerticles.size)
    }

    @Test
    fun `should handle mix of successful and failing deployments`() = runBlocking {
        deployer.addEventLoop<TestVerticle> { TestVerticle() }
        deployer.addWorker<FailingVerticle> { FailingVerticle() }
        deployer.addEventLoop<AnotherTestVerticle> { AnotherTestVerticle() }

        val deployedVerticles = deployer.deployAll()

        // Should contain only successful deployments
        assertEquals(2, deployedVerticles.deployedIds().size)
        assertTrue(deployedVerticles.deployedIds().all { it.isNotEmpty() })
    }

    @Test
    fun `should deploy and undeploy verticles successfully`() = runBlocking {
        deployer.addEventLoop<TestVerticle> { TestVerticle() }
        deployer.addWorker<AnotherTestVerticle> { AnotherTestVerticle() }

        // Deploy all verticles
        val deployedVerticles = deployer.deployAll()
        assertEquals(2, deployedVerticles.deployedIds().size)
        assertTrue(deployedVerticles.deployedIds().all { it.isNotEmpty() })

        // Verify verticles are deployed in Vertx
        val vertxDeploymentsBefore = vertx.deploymentIDs()
        assertTrue(
            deployedVerticles.deployedIds().all { id -> vertxDeploymentsBefore.contains(id) }
        )

        // Undeploy all verticles
        deployedVerticles.undeployAll()

        // Verify verticles are no longer deployed in Vertx
        val vertxDeploymentsAfter = vertx.deploymentIDs()
        assertTrue(
            deployedVerticles.deployedIds().none { id -> vertxDeploymentsAfter.contains(id) }
        )
    }

    @Test
    fun `should handle undeployment when no verticles were deployed`() = runBlocking {
        // Should not throw any exception when undeploying without prior deployments
        val deployedVerticles = deployer.deployAll()
        deployedVerticles.undeployAll()
    }

    @Test
    fun `should handle partial undeployment failures gracefully`() = runBlocking {
        deployer.addEventLoop<TestVerticle> { TestVerticle() }
        deployer.addWorker<AnotherTestVerticle> { AnotherTestVerticle() }

        // Deploy verticles
        val deployedVerticles = deployer.deployAll()
        assertEquals(2, deployedVerticles.deployedIds().size)

        // Manually undeploy one verticle to simulate partial failure scenario
        vertx.undeploy(deployedVerticles.deployedIds()[0])

        // Should handle the mix of already undeployed and still deployed verticles
        deployedVerticles.undeployAll()

        // Verify all deployment IDs are processed (no exception thrown)
        val vertxDeploymentsAfter = vertx.deploymentIDs()
        assertTrue(
            deployedVerticles.deployedIds().none { id -> vertxDeploymentsAfter.contains(id) }
        )
    }

    @Test
    fun `should handle repeated deploy and undeploy cycles`() = runBlocking {
        deployer.addEventLoop<TestVerticle> { TestVerticle() }
        deployer.addWorker<AnotherTestVerticle> { AnotherTestVerticle() }

        repeat(5) { cycle ->
            // Deploy all verticles
            val deployedVerticles = deployer.deployAll()
            assertEquals(
                2,
                deployedVerticles.deployedIds().size,
                "Cycle $cycle: Should deploy 2 verticles",
            )
            assertTrue(
                deployedVerticles.deployedIds().all { it.isNotEmpty() },
                "Cycle $cycle: All deployment IDs should be valid",
            )

            // Verify verticles are deployed in Vertx
            val vertxDeployments = vertx.deploymentIDs()
            assertTrue(
                deployedVerticles.deployedIds().all { id -> vertxDeployments.contains(id) },
                "Cycle $cycle: All verticles should be registered with Vertx",
            )

            // Undeploy all verticles
            deployedVerticles.undeployAll()

            // Verify verticles are no longer deployed in Vertx
            val vertxDeploymentsAfter = vertx.deploymentIDs()
            assertTrue(
                deployedVerticles.deployedIds().none { id -> vertxDeploymentsAfter.contains(id) },
                "Cycle $cycle: All verticles should be undeployed from Vertx",
            )
        }
    }
}

class TestVerticle : CoroutineVerticle() {
    override suspend fun start() {
        // Simple test verticle that starts successfully
    }
}

class AnotherTestVerticle : CoroutineVerticle() {
    override suspend fun start() {
        // Another simple test verticle
    }
}

class ConfigurableTestVerticle : CoroutineVerticle() {
    override suspend fun start() {
        // Verticle that can be configured
        val customValue = config.getString("custom")
        // Process configuration as needed
    }
}

class FailingVerticle : CoroutineVerticle() {
    override suspend fun start() {
        throw RuntimeException("Intentional failure for testing")
    }
}
