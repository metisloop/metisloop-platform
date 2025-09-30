import java.time.Duration

plugins {
    id("metisloop.enable-kotlin")
    id("metisloop.enable-tests")
}

dependencies {
    testImplementation(project(":tests:shared"))
}

tasks.test {
    // Force test forking to ensure proper isolation
    forkEvery = 1

    // Set explicit timeouts
    timeout.set(Duration.ofMinutes(10))

    // Ensure proper cleanup
    systemProperty("junit.jupiter.execution.timeout.default", "600s")
    systemProperty("junit.jupiter.execution.timeout.test", "600s")

    // JVM settings for tests
    jvmArgs("-XX:+UseG1GC", "-Xmx1g", "-Xms512m")

    // Ensure tests run sequentially to avoid resource conflicts
    maxParallelForks = 1
}


