plugins {
    id("metisloop.app-build")
}
dependencies{
    api(project(":services:flow:api"))

    api(project(":services:scenario:api"))
    api(project(":services:scenario:db"))
    api(project(":shared:proto"))
    api(project(":shared:lib"))
}

shadowJarConfig {
    mainClass = "metisloop.services.scenario.app.ScenarioServiceAppKt"
}