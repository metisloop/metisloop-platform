plugins {
    id("metisloop.api-build")
    id("metisloop.enable-tests")
}

dependencies{
    implementation(project(":shared:lib"))

    implementation(libs.mcp.kotlin)
}
