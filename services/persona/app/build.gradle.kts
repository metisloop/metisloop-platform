plugins {
    id("metisloop.app-build")
    id("metisloop.migration-build")
}

dependencies{
    implementation(project(":services:persona:api"))
    implementation(project(":shared:api"))
    implementation(project(":shared:lib"))
    implementation(project(":shared:tools"))
}

project.extra["mainClass"] = "metisloop.services.persona.PersonaServiceAppKt"
