plugins {
    id("metisloop.enable-kotlin")
    id("metisloop.enable-tests")
}

dependencies {
    testImplementation(project(":tests:shared"))
}


