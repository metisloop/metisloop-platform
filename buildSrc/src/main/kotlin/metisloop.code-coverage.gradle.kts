plugins {
    id("metisloop.kotlin-build")
    id("org.jetbrains.kotlinx.kover")
}

kover {
    reports {
        filters {
            excludes {
                packages("metisloop.shared.proto")
            }
        }
        verify {
            rule {
                minBound(40)
            }
        }
    }
}


