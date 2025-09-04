package metisloop.shared.lib.grpc

import io.grpc.Grpc
import io.grpc.Metadata
import io.grpc.MethodDescriptor
import io.grpc.ServerCall
import io.grpc.ServerCallHandler
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.net.SocketAddress
import kotlin.test.assertNotNull
import org.junit.jupiter.api.Test

class ServiceMetricsInterceptorTest {

    private val interceptor = ServiceMetricsInterceptor()

    @Test
    fun `should create interceptor successfully`() {
        assertNotNull(interceptor)
        assertNotNull(interceptor.logger)
    }

    @Test
    fun `should intercept call and delegate to next handler`() {
        val call = mockk<ServerCall<String, String>>()
        val headers = Metadata()
        val next = mockk<ServerCallHandler<String, String>>()
        val listener = mockk<ServerCall.Listener<String>>()
        val methodDescriptor = mockk<MethodDescriptor<String, String>>()
        val remoteAddress = mockk<SocketAddress>()
        val localAddress = mockk<SocketAddress>()

        every { call.methodDescriptor } returns methodDescriptor
        every { methodDescriptor.fullMethodName } returns "test.Service/TestMethod"
        every { call.attributes } returns
            io.grpc.Attributes.newBuilder()
                .set(Grpc.TRANSPORT_ATTR_REMOTE_ADDR, remoteAddress)
                .set(Grpc.TRANSPORT_ATTR_LOCAL_ADDR, localAddress)
                .build()
        every { remoteAddress.toString() } returns "127.0.0.1:12345"
        every { localAddress.toString() } returns "127.0.0.1:9090"
        every { next.startCall(any(), any()) } returns listener

        val result = interceptor.interceptCall(call, headers, next)

        assertNotNull(result)
        verify { next.startCall(any(), any()) }
    }
}
