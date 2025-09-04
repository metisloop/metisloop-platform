plugins {
    kotlin("jvm")
    id("metisloop.setup-repositories")
    id("com.diffplug.spotless")
}

kotlin {
  jvmToolchain(21)
}

spotless {
    kotlin {
        target("src/**/*.kt") // Specify the location of Kotlin source files
        ktfmt("0.56") // Use the ktfmt formatter
            .kotlinlangStyle()

    }
}
