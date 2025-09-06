plugins {
  id("metisloop.enable-tests")
}

dependencies {
    implementation(project(":shared:lib"))

    implementation(libs.junit.jupiter.api)
    implementation(libs.junit.jupiter.engine)
    implementation(libs.vertx.junit5)
}

tasks.test {
    useJUnitPlatform()
}

