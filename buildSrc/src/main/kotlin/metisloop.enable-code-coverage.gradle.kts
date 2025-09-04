plugins {
    id("metisloop.enable-kotlin")
    id("org.jetbrains.kotlinx.kover")
}

kover {
    reports {
        filters {
            excludes {
                packages("metisloop.shared.proto")
            }
        }
        verify {
            rule {
                minBound(20)
            }
        }
    }
}

tasks.withType<Test> {
    val koverAgentArgsFile = layout.buildDirectory.file("tmp/test/kover-agent.args")
    doFirst {
        val agentFile = koverAgentArgsFile.get().asFile
        agentFile.parentFile.mkdirs()
        if (!agentFile.exists()) {
            agentFile.writeText("")
        }
    }
}


