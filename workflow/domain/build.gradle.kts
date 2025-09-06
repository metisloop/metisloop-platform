plugins {
    id("metisloop.enable-protobuf")
}

dependencies {
    api(project(":shared:api"))  // For ProtoEnvelope
    api(project(":shared:lib"))  // For BaseVerticle and other shared libs
}