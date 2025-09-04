package metisloop.shared.lib.grpc

import com.google.common.base.Stopwatch
import io.grpc.ForwardingServerCall
import io.grpc.Grpc
import io.grpc.Metadata
import io.grpc.ServerCall
import io.grpc.ServerCallHandler
import io.grpc.ServerInterceptor
import io.grpc.Status
import java.util.concurrent.TimeUnit
import metisloop.shared.lib.ext.getValue
import org.slf4j.Logger
import org.slf4j.LoggerFactory

class ServiceMetricsInterceptor : ServerInterceptor {
    val logger: Logger = LoggerFactory.getLogger(ServiceMetricsInterceptor::class.java)

    override fun <ReqT : Any, RespT : Any> interceptCall(
        call: ServerCall<ReqT, RespT>,
        headers: Metadata,
        next: ServerCallHandler<ReqT, RespT>,
    ): ServerCall.Listener<ReqT> {
        val sw = Stopwatch.createStarted()
        val methodName = call.methodDescriptor.fullMethodName

        val remoteIpAddress =
            headers.getValue("x-forwarded-for")
                ?: call.attributes[Grpc.TRANSPORT_ATTR_REMOTE_ADDR]?.toString()
                ?: "Unknown Remote IP"

        val localIpAddress =
            call.attributes[Grpc.TRANSPORT_ATTR_LOCAL_ADDR]?.toString() ?: "Unknown Local IP"

        // Wrap the ServerCall to capture when the response is completed
        val wrappedCall =
            object : ForwardingServerCall.SimpleForwardingServerCall<ReqT, RespT>(call) {
                override fun close(status: Status, trailers: Metadata) {
                    // Stop the stopwatch when the call is closed
                    sw.stop()
                    logger.info(
                        "[$localIpAddress/$remoteIpAddress] Method $methodName took ${sw.elapsed(TimeUnit.MILLISECONDS)} millis to execute"
                    )
                    super.close(status, trailers)
                }
            }
        // Proceed with the next handler
        return next.startCall(wrappedCall, headers)
    }
}
