package metisloop.test.shared

fun runSafetly(block: (AppTools) -> Unit) {
    val appTools = AppTools()
    try {
        block(appTools)
    } catch (e: Exception) {
        e.printStackTrace()
    } finally {
        appTools.shutdownAll()
    }
}
