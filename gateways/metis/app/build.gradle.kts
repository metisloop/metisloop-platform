plugins {
    id("metisloop.app-build")
}
dependencies{
    api(project(":shared:lib"))
    api(project(":shared:proto"))

    // APIs
    api(project(":services:persona:api"))
    api(project(":services:scenario:api"))
    api(project(":gateways:metis:api"))
}

shadowJarConfig {
    mainClass = "metisloop.gateways.metis.app.MetisGatewayAppKt"
}
