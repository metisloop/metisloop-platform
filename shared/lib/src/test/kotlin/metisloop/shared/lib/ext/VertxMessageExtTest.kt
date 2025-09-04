package metisloop.shared.lib.ext

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import io.vertx.core.eventbus.Message
import metisloop.shared.lib.ErrorResponse
import metisloop.shared.lib.ErrorResponses
import org.junit.jupiter.api.Test

class VertxMessageExtTest {

    @Test
    fun `fail should call message fail with error response code and message`() {
        val mockMessage = mockk<Message<String>>(relaxed = true)
        val errorResponse = ErrorResponse(404, "Not Found")

        every { mockMessage.fail(any<Int>(), any()) } returns Unit

        mockMessage.fail(errorResponse)

        verify { mockMessage.fail(404, "Not Found") }
    }

    @Test
    fun `fail should work with INTERNAL_ERROR_RESPONSE`() {
        val mockMessage = mockk<Message<Any>>(relaxed = true)

        every { mockMessage.fail(any<Int>(), any()) } returns Unit

        mockMessage.fail(ErrorResponses.INTERNAL_ERROR_RESPONSE)

        verify { mockMessage.fail(500, "Internal Server Error") }
    }
}
