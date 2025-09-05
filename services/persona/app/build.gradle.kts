plugins {
    id("metisloop.app-build")
}
dependencies{
    api(project(":services:persona:api"))
    api(project(":services:persona:db"))
    api(project(":shared:api"))
    api(project(":shared:lib"))
}

shadowJarConfig {
    mainClass = "metisloop.services.persona.app.PersonaServiceAppKt"
}
