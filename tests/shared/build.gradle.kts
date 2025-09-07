plugins {
    id("metisloop.enable-protobuf")
}

dependencies {
    api(project(":shared:lib"))
    api(project(":shared:tools"))
    api(project(":shared:proto"))

    // gateways
    api(project(":gateways:metis:app"))

    // apps
    api(project(":services:persona:app"))
    api(project(":services:flow:app"))
    api(project(":services:model:app"))

    // flows
    api(project(":workflow:flows:scenario-simulation-v1"))
}


