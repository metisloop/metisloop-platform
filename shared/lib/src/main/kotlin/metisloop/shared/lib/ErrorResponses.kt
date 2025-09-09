package metisloop.shared.lib

object ErrorResponses {

    val INTERNAL_ERROR_RESPONSE = ErrorResponse(500, "Internal Server Error")
    val REQUEST_ERROR_RESPONSE = ErrorResponse(501, "Request Error")
    val NOT_FOUND_ERROR_RESPONSE = ErrorResponse(501, "Entity not Found")
}

data class ErrorResponse(val code: Int, val message: String)
