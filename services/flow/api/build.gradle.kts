plugins {
    id("metisloop.api-build")
}

dependencies{
    implementation(project(":shared:api"))
    implementation(project(":shared:lib"))

    implementation(project(":workflow:domain"))
}

