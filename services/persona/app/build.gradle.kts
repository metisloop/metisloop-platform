plugins {
    id("metisloop.app-build")
    id("metisloop.migration-build")
}

migrationBuild {
    packageName = "metisloop.services.persona.db"
    schema = "persona"
}

dependencies{
    implementation(project(":services:persona:api"))
    implementation(project(":shared:api"))
    implementation(project(":shared:lib"))
    implementation(project(":shared:tools"))
}

project.extra["mainClass"] = "metisloop.services.persona.PersonaServiceAppKt"
