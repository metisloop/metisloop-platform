package metisloop.shared.lib.app

import io.vertx.core.Vertx
import io.vertx.core.json.JsonObject
import io.vertx.junit5.VertxExtension
import io.vertx.junit5.VertxTestContext
import io.vertx.kotlin.coroutines.CoroutineVerticle
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import kotlin.test.assertEquals
import kotlin.test.assertTrue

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
    fun `should add event loop verticle`() {
        deployer.addEventLoop<TestVerticle> { TestVerticle() }
        
        assertEquals(1, deployer.eventLoopVerticles.size)
        assertEquals(TestVerticle::class, deployer.eventLoopVerticles[0].type)
    }

    @Test
    fun `should add worker verticle`() {
        deployer.addWorker<TestVerticle> { TestVerticle() }
        
        assertEquals(1, deployer.workerVerticles.size)
        assertEquals(TestVerticle::class, deployer.workerVerticles[0].type)
    }

    @Test
    fun `should deploy all verticles successfully`() = runBlocking {
        deployer.addEventLoop<TestVerticle> { TestVerticle() }
        deployer.addWorker<TestVerticle> { TestVerticle() }
        
        val deploymentIds = deployer.deployAll()
        
        assertEquals(2, deploymentIds.size)
        assertTrue(deploymentIds.all { it.isNotEmpty() })
    }
}

class TestVerticle : CoroutineVerticle() {
    override suspend fun start() {
        // Simple test verticle
    }
}