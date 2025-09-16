plugins {
    id("metisloop.enable-protobuf")
    id("metisloop.enable-tests")
}

dependencies {
    api(project(":workflow:flows:shared"))
    api(project(":workflow:flows:prompts"))
    api(project(":workflow:domain"))
}