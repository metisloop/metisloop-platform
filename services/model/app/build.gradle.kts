plugins {
    id("metisloop.app-build")
}
dependencies {
    api(project(":shared:proto"))
    api(project(":shared:lib"))

    api(project(":services:model:api"))

    implementation(libs.openai)
}

shadowJarConfig {
    mainClass = "metisloop.services.model.app.ModelServiceAppKt"
}
