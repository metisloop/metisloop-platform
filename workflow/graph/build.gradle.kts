plugins {
    id("metisloop.enable-protobuf")
}

dependencies {
    api(project(":workflow:domain"))
    api(project(":shared:proto"))
    api(project(":shared:lib"))
}



