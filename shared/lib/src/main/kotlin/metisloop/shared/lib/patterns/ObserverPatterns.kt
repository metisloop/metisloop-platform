package metisloop.shared.lib.patterns

import io.grpc.stub.ClientCallStreamObserver
import io.grpc.stub.ClientResponseObserver

fun <RES> observeSafely(
    onNext: (RES) -> Unit = { println("Received event: $it") },
    onError: (t: Throwable) -> Unit = { println("Stream error: ${it.message}") },
    onComplete: () -> Unit = { println("Stream completed") },
): CancellableObserver<Any, RES> {
    return CancellableObserver(onNext = onNext, onError = onError, onComplete = onComplete)
}

class CancellableObserver<REQ, RES>(
    private val onNext: (RES) -> Unit,
    private val onError: (Throwable) -> Unit,
    private val onComplete: () -> Unit,
) : ClientResponseObserver<REQ, RES> {

    private var requestStream: ClientCallStreamObserver<REQ>? = null

    override fun beforeStart(requestStream: ClientCallStreamObserver<REQ>) {
        this.requestStream = requestStream
    }

    override fun onNext(value: RES) {
        this.onNext.invoke(value)
    }

    override fun onError(t: Throwable) {
        this.onError.invoke(t)
    }

    override fun onCompleted() {
        this.onComplete.invoke()
    }

    fun cancel(reason: String = "Client cancelled") {
        requestStream?.cancel(reason, null)
    }
}
