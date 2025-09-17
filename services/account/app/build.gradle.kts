plugins {
    id("metisloop.app-build")
}
dependencies {
    api(project(":services:account:api"))
    api(project(":services:account:db"))
    api(project(":shared:lib"))
}

shadowJarConfig {
    mainClass = "metisloop.services.flow.app.FlowServiceAppKt"
}
