plugins {
    id("metisloop.db-build")
}

dependencies {
    api(project(":shared:tools"))
    api(project(":shared:lib"))
}

migrationBuild {
    packageName = "metisloop.services.browseragent.db"
    schema = "browseragent"
}
