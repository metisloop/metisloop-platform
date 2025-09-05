plugins {
    id("metisloop.app-build")
}
dependencies{
    implementation(project(":services:persona:api"))
    implementation(project(":services:persona:db"))
    implementation(project(":shared:api"))
    implementation(project(":shared:lib"))
}

shadowJarConfig {
    mainClass = "metisloop.services.persona.PersonaServiceAppKt"
}
