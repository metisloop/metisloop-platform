plugins {
    id("metisloop.enable-kotlin")
    id("metisloop.enable-code-coverage")
}

dependencies {
    api(project(":shared:lib"))
    api(project(":workflow:graph"))
}



