plugins {
    id("metisloop.kotlin-build")
    id("metisloop.migration-build")
}

dependencies {
    implementation(project(":shared:tools"))
}

migrationBuild {
    packageName = "metisloop.services.persona.db"
    schema = "persona"
}
