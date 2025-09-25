package metisloop.shared.lib.client

import com.google.cloud.storage.Storage
import org.slf4j.LoggerFactory

class GcsFileDownloader(private val storage: Storage) {

    private val logger = LoggerFactory.getLogger(this::class.java)

    fun downloadAsString(bucket: String, filePathName: String, charset: String = "UTF-8"): String? {
        return try {
            val blob = storage.get(bucket, filePathName)
            if (blob == null) {
                logger.error("Blob not found: gs://$bucket/$filePathName")
                return null
            }

            val content = String(blob.getContent(), charset(charset))
            logger.info("Downloaded gs://$bucket/$filePathName (${content.length} chars)")
            content
        } catch (e: Exception) {
            logger.error("Error downloading file: gs://$bucket/$filePathName", e)
            null
        }
    }
}
