plugins {
    id("metisloop.db-build")
}

dependencies {
    api(project(":shared:tools"))
}

migrationBuild {
    packageName = "metisloop.services.persona.db"
    schema = "persona"
}
