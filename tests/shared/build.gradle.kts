plugins {
    id("metisloop.enable-protobuf")
}

dependencies {
    api(project(":shared:lib"))
    api(project(":shared:tools"))
    api(project(":shared:api"))

    api(project(":services:persona:api"))
    api(project(":services:persona:app"))
}


