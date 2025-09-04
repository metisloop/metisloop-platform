plugins {
    id("metisloop.enable-protobuf")
    id("metisloop.enable-code-coverage")
}

dependencies {
    // Jackson + JSON Schema
    api(libs.jackson.core)
    api(libs.jackson.jsonschema)
    api(libs.jackson.kotlin)
    api(libs.jsonschema.generator)

    // telemetry
    api(libs.opentelemetry.api)
    api(libs.opentelemetry.sdk)
    api(libs.opentelemetry.sdk.metrics)
    api(libs.opentelemetry.exporter.otlp)

    // Vert.x
    api(libs.vertx.core)
    api(libs.vertx.config)
    api(libs.vertx.grpc)
    api(libs.vertx.json.schema)
    api(libs.vertx.kafka.client)
    api(libs.vertx.kotlin)
    api(libs.vertx.kotlin.coroutines)

    // gRPC + Protobuf
    api(libs.grpc.kotlin.stub)
    api(libs.grpc.protobuf)
    api(libs.grpc.netty.shaded)
    api(libs.grpc.services)
    api(libs.protobuf.kotlin)
    api(libs.protobuf.util)

    // HTTP / IO
    api(libs.jsoup)
    api(libs.okhttp)
    api(libs.okhttp.logging)
    api(libs.okio)

    // Config
    api(libs.dotenv)

    // Logging
    api(libs.log4j.api)
    api(libs.log4j.core)
    api(libs.log4j.slf4j.impl)
    api(libs.log4j.slf4j2.impl)
    api(libs.slf4j.api)

    // db
    api(libs.jooq.codegen)
    api(libs.hikaricp)
    api(libs.postgresql)

    // Test dependencies
    testImplementation(libs.junit.jupiter.api)
    testImplementation(libs.vertx.junit5)
    testImplementation("org.jetbrains.kotlin:kotlin-test-junit5")
    testImplementation(libs.mockk)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.test {
    useJUnitPlatform()
}

