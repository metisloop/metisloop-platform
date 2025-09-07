plugins {
    id("metisloop.enable-protobuf")
}

dependencies {
    api(project(":shared:proto"))  // For ProtoEnvelope
    api(project(":shared:lib"))  // For BaseVerticle and other shared libs
}