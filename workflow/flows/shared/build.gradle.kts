plugins {
    id("metisloop.enable-kotlin")
    id("metisloop.enable-tests")
}

dependencies {
    api(project(":shared:lib"))
    api(project(":workflow:domain"))
    api(project(":workflow:graph"))
}



