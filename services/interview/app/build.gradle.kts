plugins {
    id("metisloop.app-build")
}

dependencies{
    // services
    api(project(":services:flow:api"))
    api(project(":services:persona:api"))

    // flows
    api(project(":workflow:flows:interview-session-v1"))

    // core
    api(project(":services:interview:api"))
    api(project(":services:interview:db"))
    api(project(":shared:lib"))
}

shadowJarConfig {
    mainClass = "metisloop.services.interview.app.InterviewServiceAppKt"
}
