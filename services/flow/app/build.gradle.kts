plugins {
    id("metisloop.app-build")
}
dependencies {
    api(project(":services:flow:api"))
    api(project(":services:flow:db"))

    // flow services
    api(project(":services:model:api"))
    api(project(":services:browseruse:api"))

    // workflow infra
    api(project(":workflow:controller"))
    api(project(":workflow:flows:scenario-runner-v1"))
    api(project(":workflow:flows:regression-steps-v1"))
}

shadowJarConfig {
    mainClass = "metisloop.services.flow.app.FlowServiceAppKt"
}
