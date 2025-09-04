plugins {
    id("metisloop.kotlin-build")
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
                minBound(40)
            }
        }
    }
}

tasks.withType<Test> {
    doFirst {
        val koverAgentArgsFile = project.layout.buildDirectory.file("tmp/test/kover-agent.args").get().asFile
        koverAgentArgsFile.parentFile.mkdirs()
        if (!koverAgentArgsFile.exists()) {
            koverAgentArgsFile.writeText("")
        }
    }
}


