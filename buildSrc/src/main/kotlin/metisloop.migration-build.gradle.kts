import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar
import java.time.Instant

plugins {
  id("metisloop.kotlin-build")
}

tasks.register<JavaExec>("generateDbStubs") {
    group = "build"
    description = "Generates Java stubs from the migration scripts"
    classpath = sourceSets["main"].compileClasspath
    mainClass.set("metisloop.shared.tools.db.GenerateStubsToolKt")
    args("metisloop.services.persona.db", "build/generated/source/main/kotlin")

    outputs.dir("build/generated/source/main/kotlin/metisloop/services/persona/db") // prevent unnecessary re-execution
}

tasks.named("compileKotlin") {
    dependsOn("generateDbStubs")
}
