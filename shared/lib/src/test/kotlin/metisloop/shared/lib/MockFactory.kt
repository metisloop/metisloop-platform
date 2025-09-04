package metisloop.shared.lib

import io.grpc.Grpc
import io.grpc.Metadata
import io.grpc.MethodDescriptor
import io.grpc.ServerCall
import io.grpc.ServerCallHandler
import io.mockk.every
import io.mockk.mockk
import java.net.SocketAddress
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Response
import okhttp3.ResponseBody

object MockFactory {

    fun createMockServerCall(
        methodName: String = "test.Service/TestMethod",
        remoteAddress: String = "127.0.0.1:12345",
        localAddress: String = "127.0.0.1:9090",
    ): ServerCall<String, String> {
        val call = mockk<ServerCall<String, String>>()
        val methodDescriptor = mockk<MethodDescriptor<String, String>>()
        val remoteAddr = mockk<SocketAddress>()
        val localAddr = mockk<SocketAddress>()

        every { call.methodDescriptor } returns methodDescriptor
        every { methodDescriptor.fullMethodName } returns methodName
        every { remoteAddr.toString() } returns remoteAddress
        every { localAddr.toString() } returns localAddress
        every { call.attributes } returns
            io.grpc.Attributes.newBuilder()
                .set(Grpc.TRANSPORT_ATTR_REMOTE_ADDR, remoteAddr)
                .set(Grpc.TRANSPORT_ATTR_LOCAL_ADDR, localAddr)
                .build()
        every { call.close(any(), any()) } returns Unit

        return call
    }

    fun createMockServerCallHandler(): ServerCallHandler<String, String> {
        val handler = mockk<ServerCallHandler<String, String>>()
        val listener = mockk<ServerCall.Listener<String>>()
        every { handler.startCall(any(), any()) } returns listener
        return handler
    }

    fun createMockMetadata(headers: Map<String, String> = emptyMap()): Metadata {
        val metadata = Metadata()
        headers.forEach { (key, value) ->
            metadata.put(Metadata.Key.of(key, Metadata.ASCII_STRING_MARSHALLER), value)
        }
        return metadata
    }

    fun createMockOkHttpClient(
        successful: Boolean = true,
        responseCode: Int = 200,
        responseMessage: String = "OK",
    ): OkHttpClient {
        val client = mockk<OkHttpClient>()
        val call = mockk<Call>()
        val response = mockk<Response>()
        val responseBody = mockk<ResponseBody>()

        every { client.newCall(any()) } returns call
        every { call.execute() } returns response
        every { response.isSuccessful } returns successful
        every { response.code } returns responseCode
        every { response.message } returns responseMessage
        every { response.body } returns responseBody
        every { response.close() } returns Unit

        return client
    }

    fun createMockFailingOkHttpClient(
        exception: Exception = RuntimeException("Network error")
    ): OkHttpClient {
        val client = mockk<OkHttpClient>()
        val call = mockk<Call>()

        every { client.newCall(any()) } returns call
        every { call.execute() } throws exception

        return client
    }
}
