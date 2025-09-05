plugins {
    id("metisloop.enable-protobuf")
}

dependencies {
    api(project(":shared:lib"))
    api(project(":shared:tools"))
    api(project(":shared:api"))

    // apps
    api(project(":services:persona:app"))
    api(project(":gateways:metis:app"))
}


