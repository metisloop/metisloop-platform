package metisloop.shared.api.ext

import metisloop.shared.api.ResponseStatus
import metisloop.shared.api.responseStatus
import metisloop.shared.api.status.StatusError

fun failStatus(message: StatusError) = responseStatus {
    code = message.code
    errorMessage = message.message
}

fun successStatus() = responseStatus { code = ResponseStatus.StatusCode.STATUS_CODE_SUCCESS }

fun ResponseStatus.isSuccess() = code == ResponseStatus.StatusCode.STATUS_CODE_SUCCESS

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
