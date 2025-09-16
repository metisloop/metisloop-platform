plugins {
    id("metisloop.enable-kotlin")
    id("metisloop.enable-tests")
}

dependencies {
    api(project(":shared:lib"))
    api(project(":workflow:domain"))
    api(project(":workflow:graph"))

    implementation("io.pebbletemplates:pebble:3.2.4")

    // flow services
    api(project(":services:model:api"))
    api(project(":services:browseruse:api"))
}



