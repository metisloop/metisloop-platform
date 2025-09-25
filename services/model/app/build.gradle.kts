plugins {
    id("metisloop.app-build")
}
dependencies {
    api(project(":shared:lib"))

    api(project(":services:model:api"))
    api(project(":services:model:db"))

    implementation(libs.openai)
    implementation(libs.pebble)
}

shadowJarConfig {
    mainClass = "metisloop.services.model.app.ModelServiceAppKt"
}
