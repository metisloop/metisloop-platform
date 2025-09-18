plugins {
    id("metisloop.app-build")
}
dependencies{
    // services
    api(project(":services:flow:api"))
    api(project(":services:persona:api"))

    // flows
    api(project(":workflow:flows:scenario-runner-v1"))
    api(project(":workflow:flows:regression-steps-v1"))

    // core
    api(project(":services:scenario:api"))
    api(project(":services:scenario:db"))
    api(project(":shared:lib"))

    // GCS for URL signing
    implementation(libs.google.cloud.storage)
}

shadowJarConfig {
    mainClass = "metisloop.services.scenario.app.ScenarioServiceAppKt"
}