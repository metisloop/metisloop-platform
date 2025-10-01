plugins {
    id("metisloop.app-build")
}

dependencies {
    implementation(project(":services:model:app"))
    implementation(project(":services:flow:app"))
    implementation(project(":services:interview:app"))
    implementation(project(":services:persona:app"))
    implementation(project(":services:scenario:app"))
    implementation(project(":services:account:app"))
    implementation(project(":gateways:metis:app"))

}

shadowJarConfig {
    mainClass = "metisloop.orchestrator.ServiceOrchestrator"
}
