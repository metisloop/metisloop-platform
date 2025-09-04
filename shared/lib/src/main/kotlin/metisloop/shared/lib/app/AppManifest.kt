package metisloop.shared.lib.app

import java.io.File
import java.util.jar.JarFile
import org.slf4j.LoggerFactory

object AppManifest {
    private val logger = LoggerFactory.getLogger(AppManifest::class.java)
    val details: ManifestDetails by lazy { getManifestDetails() }
}

private fun getManifestDetails(): ManifestDetails {
    val logger = LoggerFactory.getLogger(AppManifest::class.java)
    return try {
        val jarPath =
            File(AppManifest::class.java.protectionDomain.codeSource.location.toURI().path)
        JarFile(jarPath).use { jarFile ->
            val mainAttributes = jarFile.manifest.mainAttributes
            val serviceName = mainAttributes.getValue("Implementation-Title") ?: "Unknown"
            val serverVersion = mainAttributes.getValue("Implementation-Version") ?: "Unknown"
            ManifestDetails(serviceName, serverVersion)
        }
    } catch (e: Exception) {
        logger.warn("Failed to read manifest details: ${e.message}")
        ManifestDetails("Unknown", "Unknown")
    }
}

data class ManifestDetails(val serviceName: String, val serverVersion: String)
