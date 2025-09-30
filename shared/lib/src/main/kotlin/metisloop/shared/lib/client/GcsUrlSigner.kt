package metisloop.shared.lib.client

import com.google.cloud.storage.Storage
import com.google.common.base.Stopwatch
import java.time.Duration
import java.util.WeakHashMap
import java.util.concurrent.TimeUnit
import org.slf4j.LoggerFactory

class GcsUrlSigner(
    private val storage: Storage,
    private val defaultExpiration: Duration = Duration.ofDays(1),
) {

    private val logger = LoggerFactory.getLogger(this::class.java)
    private val urlCache = WeakHashMap<String, CacheEntry>()

    private data class CacheEntry(val signedUrl: String, val expiresAt: Long) {
        fun isExpired(): Boolean = System.currentTimeMillis() > expiresAt
    }

    fun maybeSignUrl(gcsUrl: String, expiration: Duration = defaultExpiration): String {
        if (!gcsUrl.startsWith("gs://")) {
            return gcsUrl
        }

        // Check cache first
        urlCache[gcsUrl]?.let { cacheEntry ->
            if (!cacheEntry.isExpired()) {
                logger.debug("Returning cached signed URL for $gcsUrl")
                return cacheEntry.signedUrl
            } else {
                // Remove expired entry
                urlCache.remove(gcsUrl)
            }
        }

        val sw = Stopwatch.createStarted()
        return try {
            val (bucket, blobName) = parseGcsUrl(gcsUrl)
            val blob = storage.get(bucket, blobName) ?: return gcsUrl
            val signedUrl = blob.signUrl(expiration.toMillis(), TimeUnit.MILLISECONDS).toString()

            // Cache the signed URL for half the expiration time
            val cacheExpirationTime = System.currentTimeMillis() + (expiration.toMillis() / 2)
            urlCache[gcsUrl] = CacheEntry(signedUrl, cacheExpirationTime)

            signedUrl
        } catch (e: Exception) {
            logger.error("error signing url :$gcsUrl", e)
            gcsUrl
        } finally {
            sw.stop()
            logger.info("signUrl took ${sw.elapsed(TimeUnit.MILLISECONDS)} ms for $gcsUrl")
        }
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
