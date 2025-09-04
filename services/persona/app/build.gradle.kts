plugins {
    id("metisloop.app-build")
}

dependencies{
    implementation(project(":shared:lib"))
}

project.extra["mainClass"] = "metisloop.services.persona.PersonaServiceApplicationKt"
