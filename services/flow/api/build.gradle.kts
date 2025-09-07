plugins {
    id("metisloop.api-build")
}

dependencies{
    implementation(project(":shared:proto"))
    implementation(project(":shared:lib"))

    implementation(project(":workflow:domain"))
}

