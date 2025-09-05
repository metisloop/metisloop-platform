package metisloop.shared.lib.ext

import com.google.protobuf.Timestamp
import java.time.LocalDateTime
import java.time.ZoneOffset

fun LocalDateTime.asProtoTimestamp(): Timestamp {
    val instant = this.toInstant(ZoneOffset.UTC) // Convert LocalDateTime to Instant in UTC
    return Timestamp.newBuilder().setSeconds(instant.epochSecond).setNanos(instant.nano).build()
}
