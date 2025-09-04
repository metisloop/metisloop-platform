import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar
import java.time.Instant

plugins {
  id("metisloop.enable-kotlin")
}

open class MigrationBuildExtension {
    var packageName: String = ""
    var schema: String = "public"
}

val migrationBuild = extensions.create<MigrationBuildExtension>("migrationBuild")

tasks.register<JavaExec>("generateDbStubs") {
    group = "build"
    description = "Generates Java stubs from the migration scripts"
    classpath = sourceSets["main"].compileClasspath + files(sourceSets["main"].output.resourcesDir)
    mainClass.set("metisloop.shared.tools.db.GenerateStubsToolKt")
    
    // Default outputs dir - will be updated based on actual package
    outputs.dir("build/generated/source/main/kotlin")
    
    // Ensure resources are processed before generating stubs
    dependsOn("processResources")
    
    doFirst {
        if (migrationBuild.packageName.isEmpty()) {
            throw GradleException("migrationBuild.packageName must be set")
        }
        args(migrationBuild.packageName, "build/generated/source/main/kotlin", migrationBuild.schema)
    }
}

sourceSets {
    main {
        kotlin.srcDir("build/generated/source/main/kotlin")
    }
}

tasks.named("compileKotlin") {
    dependsOn("generateDbStubs")
}
