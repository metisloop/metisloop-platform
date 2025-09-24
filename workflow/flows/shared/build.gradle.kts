plugins {
    id("metisloop.enable-kotlin")
    id("metisloop.enable-tests")
}

dependencies {
    api(project(":shared:lib"))
    api(project(":workflow:domain"))
    api(project(":workflow:graph"))
    api(libs.pebble)

    // services
    api(project(":services:model:api"))
    api(project(":services:browseragent:api"))
}



