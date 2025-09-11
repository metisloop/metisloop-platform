package metisloop.shared.proto.ext

import metisloop.shared.api.ResponseStatus
import metisloop.shared.api.responseStatus
import metisloop.shared.proto.status.StatusError
import metisloop.shared.proto.status.StatusErrors.NOT_FOUND_STATUS_ERROR

fun failStatus(message: StatusError) = responseStatus {
    code = message.code
    errorMessage = message.message
}

fun notFoundStatus() = failStatus(NOT_FOUND_STATUS_ERROR)

fun validationFailedStatus() = failStatus(NOT_FOUND_STATUS_ERROR)

fun internalErrorStatus() = failStatus(NOT_FOUND_STATUS_ERROR)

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
