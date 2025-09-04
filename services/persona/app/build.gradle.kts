plugins {
    id("metisloop.app-build")
}

dependencies{
    implementation(project(":services:persona:api"))
    implementation(project(":shared:api"))
    implementation(project(":shared:lib"))
}

project.extra["mainClass"] = "metisloop.services.persona.PersonaServiceAppKt"
