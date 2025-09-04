package metisloop.shared.lib.app

import java.io.File
import java.util.jar.JarFile

object Manifest {
    val details: ManifestDetails by lazy { getManifestDetails() }
}

private fun getManifestDetails(): ManifestDetails {
    return try {
        val jarPath = File(Manifest::class.java.protectionDomain.codeSource.location.toURI().path)
        JarFile(jarPath).use { jarFile ->
            val mainAttributes = jarFile.manifest.mainAttributes
            val serviceName = mainAttributes.getValue("Implementation-Title") ?: "Unknown"
            val serverVersion = mainAttributes.getValue("Implementation-Version") ?: "Unknown"
            ManifestDetails(serviceName, serverVersion)
        }
    } catch (_: Exception) {
        ManifestDetails("Unknown", "Unknown")
    }
}

data class ManifestDetails(val serviceName: String, val serverVersion: String)
