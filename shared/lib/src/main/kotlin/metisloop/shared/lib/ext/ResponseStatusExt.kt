package metisloop.shared.lib.ext

import metisloop.shared.api.ResponseStatus
import metisloop.shared.api.responseStatus

fun notFoundStatus(message: String = "Entity not found") = responseStatus {
    code = ResponseStatus.StatusCode.STATUS_CODE_NOT_FOUND
    errorMessage = message
}

fun validationFailedStatus(message: String = "Validation Error") = responseStatus {
    code = ResponseStatus.StatusCode.STATUS_CODE_VALIDATION_ERROR
    errorMessage = message
}

fun internalErrorStatus(message: String = "Internal Error") = responseStatus {
    code = ResponseStatus.StatusCode.STATUS_CODE_INTERNAL_ERROR
    errorMessage = message
}

fun unauthenticatedStatus(message: String = "Authentication required") = responseStatus {
    code = ResponseStatus.StatusCode.STATUS_CODE_UNAUTHENTICATED
    errorMessage = message
}

fun successStatus() = responseStatus { code = ResponseStatus.StatusCode.STATUS_CODE_SUCCESS }

fun ResponseStatus.isSuccess() = code == ResponseStatus.StatusCode.STATUS_CODE_SUCCESS

fun ResponseStatus.isNotFound() = code == ResponseStatus.StatusCode.STATUS_CODE_NOT_FOUND

inline fun ResponseStatus.ifFailure(block: (String) -> Unit) {
    if (!isSuccess()) block(errorMessage)
}

inline fun ResponseStatus.ifSuccess(block: (String) -> Unit) {
    if (isSuccess()) block(errorMessage)
}

fun ResponseStatus.requireSuccess(failContext: String = "Status is not success") {
    if (!isSuccess()) {
        throw kotlin.IllegalStateException("$failContext: $errorMessage")
    }
}
