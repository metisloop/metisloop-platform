package metisloop.shared.proto.status

import metisloop.shared.api.ResponseStatus

object StatusErrors {

    val NOT_FOUND_STATUS_ERROR =
        StatusError(ResponseStatus.StatusCode.STATUS_CODE_NOT_FOUND, "Requested entity not found")

    val VALIDATION_STATUS_ERROR =
        StatusError(ResponseStatus.StatusCode.STATUS_CODE_VALIDATION_ERROR, "Validation Error")

    val INTERNAL_ERROR_STATUS_ERROR =
        StatusError(ResponseStatus.StatusCode.STATUS_CODE_INTERNAL_ERROR, "Internal Server Error")
}

data class StatusError(val code: ResponseStatus.StatusCode, val message: String)
