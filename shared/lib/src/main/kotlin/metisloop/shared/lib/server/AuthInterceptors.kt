package metisloop.shared.lib.server

import io.grpc.Context
import io.grpc.Contexts
import io.grpc.Metadata
import io.grpc.ServerCall
import io.grpc.ServerCallHandler
import io.grpc.ServerInterceptor
import io.grpc.Status
import metisloop.shared.lib.SharedConst.Headers.GATEWAY_USER_ID_HEADER
import metisloop.shared.lib.SharedConst.Headers.SERVICE_USER_ID_HEADER
import metisloop.shared.lib.ext.getValue
import org.slf4j.Logger
import org.slf4j.LoggerFactory

abstract class BaseAuthInterceptor() : ServerInterceptor {
    private val logger: Logger = LoggerFactory.getLogger(this::class.java)

    companion object {
        // Context key for user ID
        val USER_ID_CTX_KEY: Context.Key<String> = Context.key(SERVICE_USER_ID_HEADER)
    }

    override fun <ReqT : Any, RespT : Any> interceptCall(
        call: ServerCall<ReqT, RespT>,
        headers: Metadata,
        next: ServerCallHandler<ReqT, RespT>,
    ): ServerCall.Listener<ReqT> {
        val methodName = call.methodDescriptor.fullMethodName

        // Skip authentication for LoginUser endpoint
        if (methodName in excludeMethods()) {
            logger.debug("Skipping authentication for LoginUser endpoint: $methodName")
            return next.startCall(call, headers)
        }

        val userHeaderKey = userHeaderKey()

        // Extract user ID from headers
        val userId = headers.getValue(userHeaderKey)

        if (userId.isNullOrBlank()) {
            logger.warn("Missing or empty $userHeaderKey header for method $methodName")
            call.close(
                Status.UNAUTHENTICATED.withDescription("Missing required header: $userHeaderKey"),
                Metadata(),
            )
            return object : ServerCall.Listener<ReqT>() {}
        }

        logger.debug("Authenticated request for user $userId calling method $methodName")

        // Put user ID into gRPC Context so downstream handlers can access it
        val ctx = Context.current().withValue(USER_ID_CTX_KEY, userId)
        return Contexts.interceptCall(ctx, call, headers, next)
    }

    abstract fun userHeaderKey(): String

    abstract fun excludeMethods(): List<String>
}

class GatewayAuthInterceptor : BaseAuthInterceptor() {

    override fun userHeaderKey() = GATEWAY_USER_ID_HEADER

    override fun excludeMethods() = listOf("metisloop.gateways.metis.api.AccountGateway/LoginUser")
}

class ServiceAuthInterceptor : BaseAuthInterceptor() {

    override fun userHeaderKey() = SERVICE_USER_ID_HEADER

    override fun excludeMethods() = listOf("")
}
