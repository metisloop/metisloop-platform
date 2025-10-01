plugins {
    id("metisloop.app-build")
}
dependencies{
    api(project(":shared:lib"))

    // APIs
    api(project(":services:persona:api"))
    api(project(":services:scenario:api"))
    api(project(":services:account:api"))
    api(project(":services:interview:api"))
    api(project(":gateways:metis:api"))
}

shadowJarConfig {
    mainClass = "metisloop.gateways.metis.app.MetisGatewayAppKt"
}
