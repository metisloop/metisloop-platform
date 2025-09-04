package metisloop.shared.lib.ext

import io.vertx.core.eventbus.Message
import metisloop.shared.lib.ErrorResponse

fun Message<*>.fail(response: ErrorResponse) {
    this.fail(response.code, response.message)
}
