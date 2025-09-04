plugins {
    id("metisloop.kotlin-build")
    id("org.jetbrains.kotlinx.kover")
}

kover {
    reports {
        verify {
            rule {
                minBound(50)
            }
        }
    }
}


