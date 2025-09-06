plugins {
    id("metisloop.enable-protobuf")
}

dependencies {
    api(project(":workflow:domain"))
    api(project(":shared:api"))
    api(project(":shared:lib"))
}



