package metisloop.shared.lib.ext

import com.google.protobuf.Timestamp
import java.time.OffsetDateTime

fun OffsetDateTime.asProtoTimestamp(): Timestamp {
    return Timestamp.newBuilder().setSeconds(this.toEpochSecond()).setNanos(this.nano).build()
}
