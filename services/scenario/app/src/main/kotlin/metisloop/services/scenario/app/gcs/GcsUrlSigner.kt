package metisloop.services.scenario.app.gcs

import com.google.cloud.storage.Storage
import java.time.Duration
import java.util.concurrent.TimeUnit

interface GcsUrlSigner {
    fun signUrl(gcsUrl: String): String

    fun signUrls(gcsUrls: List<String>): List<String>
}

class DefaultGcsUrlSigner(
    private val storage: Storage,
    private val bucketName: String,
    private val expiration: Duration = Duration.ofDays(1),
) : GcsUrlSigner {

    override fun signUrl(gcsUrl: String): String {
        if (!gcsUrl.startsWith("gs://")) {
            return gcsUrl
        }

        return try {
            val blobName = extractBlobName(gcsUrl)
            val blob = storage.get(bucketName, blobName) ?: return gcsUrl

            val signedUrl = blob.signUrl(expiration.toMillis(), TimeUnit.MILLISECONDS)
            signedUrl.toString()
        } catch (e: Exception) {
            // Log error and return original URL as fallback
            e.printStackTrace()
            gcsUrl
        }
    }

    override fun signUrls(gcsUrls: List<String>): List<String> {
        return gcsUrls.map { signUrl(it) }
    }

    private fun extractBlobName(gcsUrl: String): String {
        // Extract blob name from gs://bucket-name/path/to/blob
        val withoutProtocol = gcsUrl.removePrefix("gs://")
        val firstSlashIndex = withoutProtocol.indexOf('/')
        return if (firstSlashIndex > 0) {
            withoutProtocol.substring(firstSlashIndex + 1)
        } else {
            throw IllegalArgumentException("Invalid GCS URL format: $gcsUrl")
        }
    }
}

class NoOpGcsUrlSigner : GcsUrlSigner {
    override fun signUrl(gcsUrl: String): String = gcsUrl

    override fun signUrls(gcsUrls: List<String>): List<String> = gcsUrls
}
