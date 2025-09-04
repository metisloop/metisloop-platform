import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar
import java.time.Instant

plugins {
  id("metisloop.setup-repositories")
  id("com.gradleup.shadow")
}

open class ShadowJarExtension {
    var mainClass: String = ""
}

val shadowJarConfig = extensions.create<ShadowJarExtension>("shadowJarConfig")

tasks.named<ShadowJar>("shadowJar") {
  archiveBaseName.set(project.name)
  mergeServiceFiles()
  isZip64 = true
  
  // Exclude problematic META-INF entries that might cause the ZIP issue
  exclude("META-INF/INDEX.LIST")
  exclude("META-INF/*.SF")
  exclude("META-INF/*.DSA") 
  exclude("META-INF/*.RSA")
  
  manifest {
    attributes(
      "Main-Class" to shadowJarConfig.mainClass,
      "Implementation-Title" to project.name,
      "Implementation-Version" to rootProject.version,
      "Built-By" to System.getProperty("user.name"),
      "Build-Jdk" to System.getProperty("java.version"),
      "Build-Timestamp" to Instant.now().toString()
    )
  }
  
  doFirst {
    if (shadowJarConfig.mainClass.isEmpty()) {
      throw GradleException("shadowJarConfig.mainClass must be set")
    }
  }
}

