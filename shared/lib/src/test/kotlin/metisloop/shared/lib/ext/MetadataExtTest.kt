package metisloop.shared.lib.ext

import io.grpc.Metadata
import kotlin.test.assertEquals
import kotlin.test.assertNull
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class MetadataExtTest {

    private lateinit var metadata: Metadata

    @BeforeEach
    fun setUp() {
        metadata = Metadata()
    }

    @Test
    fun `getValue should return value for existing header`() {
        val headerName = "x-custom-header"
        val headerValue = "custom-value"

        metadata.put(Metadata.Key.of(headerName, Metadata.ASCII_STRING_MARSHALLER), headerValue)

        val result = metadata.getValue(headerName)

        assertEquals(headerValue, result)
    }

    @Test
    fun `getValue should return null for non-existent header`() {
        val result = metadata.getValue("non-existent-header")

        assertNull(result)
    }
}
