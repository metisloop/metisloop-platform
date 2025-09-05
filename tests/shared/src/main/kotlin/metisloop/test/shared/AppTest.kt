package metisloop.test.shared

fun testSafely(block: (TestHarness) -> Unit) {
    TestHarness().use { harness -> block(harness) }
}
