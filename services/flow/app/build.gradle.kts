plugins {
    id("metisloop.app-build")
}
dependencies {
    api(project(":services:flow:api"))

    api(project(":workflow:controller"))
    api(project(":workflow:flows:scenario-runner-v1"))
}

shadowJarConfig {
    mainClass = "metisloop.services.flow.FlowServiceApplicationKt"
}
