plugins {
    `kotlin-dsl`
}

kotlin {
  jvmToolchain(21)
}

repositories {
    mavenCentral()
    gradlePluginPortal()
}


dependencies {
    implementation(libs.kotlin.gradle.plugin)
    implementation(libs.protobuf.gradle.plugin)
    implementation(libs.shadow.gradle.plugin)
    implementation(libs.spotless.gradle.plugin)
    implementation(libs.kover.gradle.plugin)
}
