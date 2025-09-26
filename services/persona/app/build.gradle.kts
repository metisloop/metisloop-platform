plugins {
    id("metisloop.app-build")
}
dependencies{
    api(project(":services:persona:api"))
    api(project(":services:persona:db"))
    api(project(":services:model:api"))
    api(project(":shared:lib"))
}

shadowJarConfig {
    mainClass = "metisloop.services.persona.app.PersonaServiceAppKt"
}
