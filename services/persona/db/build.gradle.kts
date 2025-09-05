plugins {
    id("metisloop.db-build")
}

dependencies {
    implementation(project(":shared:tools"))
}

migrationBuild {
    packageName = "metisloop.services.persona.db"
    schema = "persona"
}
