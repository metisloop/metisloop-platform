plugins {
    id("metisloop.enable-kotlin")
}

dependencies {
    implementation(project(":tests:shared"))
    implementation(libs.clerk)
}


