plugins {
    id("metisloop.app-build")
}
dependencies {
    api(project(":shared:proto"))
    api(project(":shared:lib"))
}

shadowJarConfig {
    mainClass = "metisloop.services.model.ModelServiceAppKt"
}
