package metisloop.shared.lib.codec

import com.google.protobuf.GeneratedMessage
import io.vertx.core.buffer.Buffer
import io.vertx.core.eventbus.MessageCodec

class PassThroughCodec<T : GeneratedMessage> : MessageCodec<T, T> {
    override fun encodeToWire(buffer: Buffer, s: T) {
        throw UnsupportedOperationException("PassThroughCodec is for local use only")
    }

    override fun decodeFromWire(pos: Int, buffer: Buffer): T {
        throw UnsupportedOperationException("PassThroughCodec is for local use only")
    }

    override fun transform(s: T): T = s // just return same object

    override fun name(): String = "PassThroughCodec"

    override fun systemCodecID(): Byte = -1
}
