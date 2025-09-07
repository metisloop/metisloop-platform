plugins {
    id("metisloop.enable-protobuf")
}

dependencies {
    api(project(":shared:lib"))
    api(project(":shared:tools"))
    api(project(":shared:proto"))

    // apps
    api(project(":services:persona:app"))
    api(project(":services:flow:app"))

    api(project(":workflow:flows:scenario-simulation-v1"))

    api(project(":gateways:metis:app"))
}


