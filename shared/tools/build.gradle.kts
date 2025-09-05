plugins {
    id("metisloop.enable-kotlin")
}

dependencies {
    api(libs.vertx.core)
    api(libs.vertx.config)
    api(libs.jooq)
    api(libs.jooq.kotlin)
    api(libs.postgresql)
    api(libs.jooq.codegen)
    api(libs.flyway.core)
    api(libs.flyway.database.postgresql)
    api(libs.testcontainers.core)
    api(libs.testcontainers.postgresql)

    api(libs.log4j.api)
    api(libs.log4j.core)
    api(libs.log4j.slf4j.impl)
}
