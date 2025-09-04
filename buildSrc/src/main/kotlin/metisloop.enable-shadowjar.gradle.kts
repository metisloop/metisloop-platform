import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar
import java.time.Instant

plugins {
  id("metisloop.setup-repositories")
  id("com.github.johnrengelman.shadow")
}

tasks.named<ShadowJar>("shadowJar") {
  val mainClass: String by project.extra

  archiveBaseName.set(project.name)
  mergeServiceFiles()
  from("src/main/resources") {
    include("**/*") // This includes all resources
  }
  manifest {
    attributes(
      "Main-Class" to mainClass,
      "Implementation-Title" to project.name,
      "Implementation-Version" to rootProject.version,
      "Built-By" to System.getProperty("user.name"),
      "Build-Jdk" to System.getProperty("java.version"),
      "Build-Timestamp" to Instant.now().toString()
    )
  }
}

