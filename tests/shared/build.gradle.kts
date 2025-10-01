plugins {
    id("metisloop.enable-protobuf")
}

dependencies {
    api(project(":shared:lib"))
    api(project(":shared:tools"))

    // gateways
    api(project(":gateways:metis:app"))

    // apps
    api(project(":services:account:app"))
    api(project(":services:persona:app"))
    api(project(":services:flow:app"))
    api(project(":services:model:app"))
    api(project(":services:scenario:app"))
    api(project(":services:interview:app"))
    api(project(":services:browseragent:api"))

    // flows
    api(project(":workflow:flows:scenario-runner-v1"))

    // test dependencies
    api(libs.mockk)
    api(libs.clerk)
}


