plugins {
    id("metisloop.setup-repositories")
    id("metisloop.enable-kotlin")
}

val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")

dependencies {
    // api(libs.findLibrary("protobuf.kotlin").get()) // example of how to use findLibrary



    // Test dependencies
    testApi(libs.findLibrary("junit-jupiter-api").get())
    testApi(libs.findLibrary("vertx-junit5").get())
    testApi("org.jetbrains.kotlin:kotlin-test-junit5")
    testApi(libs.findLibrary("mockk").get())
    testRuntimeOnly(libs.findLibrary("junit-jupiter-engine").get())
    testRuntimeOnly(libs.findLibrary("junit-platform-launcher").get())


}

tasks.test {
    useJUnitPlatform()
}


