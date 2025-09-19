package metisloop.shared.lib.service

import io.grpc.Context
import io.grpc.Contexts
import io.grpc.Metadata
import io.grpc.ServerCall
import io.grpc.ServerCallHandler
import io.grpc.ServerInterceptor
import io.grpc.Status
import metisloop.shared.lib.SharedConst.AuthHeader
import metisloop.shared.lib.ext.getValue
import org.slf4j.Logger
import org.slf4j.LoggerFactory

abstract class AuthInterceptor(
    private val userHeaderKey: String,
    private val ignoreMethod: List<String> = emptyList(),
) : ServerInterceptor {
    private val logger: Logger = LoggerFactory.getLogger(this::class.java)

    object GrpcContext {
        val USER_ID_CONTEXT_KEY: Context.Key<String> = Context.key("user-id")

        fun userId(): String? = USER_ID_CONTEXT_KEY.get()
    }

    override fun <ReqT : Any, RespT : Any> interceptCall(
        call: ServerCall<ReqT, RespT>,
        headers: Metadata,
        next: ServerCallHandler<ReqT, RespT>,
    ): ServerCall.Listener<ReqT> {
        val methodName = call.methodDescriptor.fullMethodName

        // Skip authentication for LoginUser endpoint
        if (methodName in ignoreMethod) {
            logger.debug("Skipping authentication for LoginUser endpoint: $methodName")
            return next.startCall(call, headers)
        }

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
        val ctx = Context.current().withValue(GrpcContext.USER_ID_CONTEXT_KEY, userId)
        return Contexts.interceptCall(ctx, call, headers, next)
    }
}

class GatewayAuthInterceptor(ignoreMethods: List<String>) :
    AuthInterceptor(AuthHeader.GATEWAY_USER_HEADER, ignoreMethods)

class ServiceAuthInterceptor(ignoreMethods: List<String>) :
    AuthInterceptor(AuthHeader.SERVICE_USER_ID, ignoreMethods)
