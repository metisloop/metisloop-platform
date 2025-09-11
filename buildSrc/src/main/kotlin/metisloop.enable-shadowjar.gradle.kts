import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar
import java.time.Instant
import org.gradle.api.file.DuplicatesStrategy

plugins {
    id("metisloop.setup-repositories")
    id("com.gradleup.shadow")
}

open class ShadowJarExtension {
    var mainClass: String = ""
}

val shadowJarConfig = extensions.create<ShadowJarExtension>("shadowJarConfig")

afterEvaluate {
    tasks.named<ShadowJar>("shadowJar") {
        archiveBaseName.set(project.name)
        isZip64 = true

        // Ensure service files are merged (default strategy EXCLUDE will drop them)
        duplicatesStrategy = DuplicatesStrategy.INCLUDE

        mergeServiceFiles {}

        manifest {
            val implementationTitle = if (project.name == "app") {
                listOfNotNull(project.parent?.parent?.name, project.parent?.name, project.name).joinToString("/")
            } else {
                project.name
            }
            
            attributes(
                "Main-Class" to shadowJarConfig.mainClass,
                "Implementation-Title" to implementationTitle,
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
}
