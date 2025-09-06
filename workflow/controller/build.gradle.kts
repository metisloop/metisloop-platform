plugins {
    id("metisloop.enable-protobuf")
    id("metisloop.enable-tests")
}

dependencies {
    api(project(":shared:lib"))
    api(project(":workflow:graph"))

    testImplementation(project(":shared:test"))

}



