plugins {
    id("metisloop.enable-kotlin")
    id("com.google.protobuf")
}

repositories {
    mavenCentral()
}

val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")

dependencies {
    api(libs.findLibrary("protobuf.kotlin").get())
}

protobuf {
    protoc {
        artifact = libs.findLibrary("protobuf.protoc").get().get().toString()
    }
    generateProtoTasks {
        all().forEach { task ->
            task.builtins {
                create("kotlin") {
                    outputSubDir = "kotlin"
                }
                create("python") {
                    outputSubDir = "python"
                }
            }
        }
    }
}

tasks.withType<Copy> {
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
}

sourceSets {
    main {
        proto {
            srcDir("src/main/proto")
        }
    }
}
