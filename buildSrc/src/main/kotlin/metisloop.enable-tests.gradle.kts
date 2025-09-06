plugins {
    id("metisloop.setup-repositories")
    `java-test-fixtures`
}

val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")

dependencies {
    // api(libs.findLibrary("protobuf.kotlin").get()) // example of how to use findLibrary

    // Test dependencies
    testApi(libs.findLibrary("junit.jupiter.api").get())
    testApi(libs.findLibrary("vertx.junit5").get())
    testApi(libs.findLibrary("kotlin.test.junit5").get())
    testApi(libs.findLibrary("mockk").get())
    testRuntimeOnly(libs.findLibrary("junit.jupiter.engine").get())
    testRuntimeOnly(libs.findLibrary("junit.platform.launcher").get())
}

tasks.test {
    useJUnitPlatform()
}


