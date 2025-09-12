package metisloop.shared.lib

object ErrorResponses {

    val INTERNAL_ERROR_RESPONSE = ErrorResponse(500, "Internal Server Error")
    val REQUEST_ERROR_RESPONSE = ErrorResponse(501, "Request Error")
    val NOT_FOUND_ERROR_RESPONSE = ErrorResponse(501, "Entity not Found")
    val VALIDATION_ERROR_RESPONSE = ErrorResponse(501, "Validation Error")
}

data class ErrorResponse(val code: Int, val message: String)
