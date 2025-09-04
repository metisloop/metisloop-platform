package metisloop.shared.lib.ext

import io.vertx.core.Future

fun <T> Future<T>.get(): T = this.toCompletionStage().toCompletableFuture().get()
