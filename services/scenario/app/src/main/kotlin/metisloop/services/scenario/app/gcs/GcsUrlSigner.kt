package metisloop.services.scenario.app.gcs

import com.google.cloud.storage.Storage
import java.time.Duration
import java.util.concurrent.TimeUnit
import org.slf4j.LoggerFactory

class GcsUrlSigner(
    private val storage: Storage,
    private val defaultExpiration: Duration = Duration.ofDays(1),
) {

    private val logger = LoggerFactory.getLogger(this::class.java)

    fun signUrl(gcsUrl: String, expiration: Duration = defaultExpiration): String {
        if (!gcsUrl.startsWith("gs://")) {
            return gcsUrl
        }
        return try {
            val (bucket, blobName) = parseGcsUrl(gcsUrl)
            val blob = storage.get(bucket, blobName) ?: return gcsUrl
            blob.signUrl(expiration.toMillis(), TimeUnit.MILLISECONDS).toString()
        } catch (e: Exception) {
            logger.error("error signing url :$gcsUrl", e)
            gcsUrl
        }
    }

    fun signUrls(gcsUrls: List<String>, expiration: Duration = defaultExpiration): List<String> {
        return gcsUrls.map { signUrl(it, expiration) }
    }

    private fun parseGcsUrl(gcsUrl: String): Pair<String, String> {
        // Format: gs://bucket-name/path/to/blob
        val withoutProtocol = gcsUrl.removePrefix("gs://")
        val firstSlashIndex = withoutProtocol.indexOf('/')
        if (firstSlashIndex <= 0) {
            throw IllegalArgumentException("Invalid GCS URL format: $gcsUrl")
        }
        val bucket = withoutProtocol.take(firstSlashIndex)
        val blob = withoutProtocol.substring(firstSlashIndex + 1)
        return bucket to blob
    }
}
