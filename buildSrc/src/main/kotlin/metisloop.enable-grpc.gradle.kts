plugins {
    id("metisloop.enable-kotlin")
    id("com.google.protobuf")
}

repositories {
    mavenCentral()
}

val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")

dependencies {
    api(libs.findLibrary("grpc.kotlin.stub").get())
    api(libs.findLibrary("grpc.protobuf").get())
    api(libs.findLibrary("grpc.netty.shaded").get())
    api(libs.findLibrary("grpc.services").get())
    api(libs.findLibrary("protobuf.kotlin").get())
    api(libs.findLibrary("kotlinx.coroutines.core").get())
}

protobuf {
    protoc {
        artifact = libs.findLibrary("protobuf-protoc").get().get().toString()
    }
    plugins {
        create("grpc") {
            artifact = libs.findLibrary("protoc-gen-grpc-java").get().get().toString()
        }
        create("grpckt") {
            artifact = libs.findLibrary("protoc-gen-grpc-kotlin").get().get().toString() + ":jdk8@jar"
        }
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
            task.plugins {
                create("grpc") {
                    outputSubDir = "java"
                }
                create("grpckt") {
                    outputSubDir = "kotlin"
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
