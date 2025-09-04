package metisloop.shared.lib.ext

import com.google.protobuf.Timestamp
import com.google.protobuf.timestamp
import java.time.*
import java.time.format.DateTimeFormatter

fun asProtoTimestamp(timestamp: String): Timestamp {
    if (timestamp.isBlank()) {
        return Timestamp.newBuilder().setSeconds(0).setNanos(0).build()
    }
    val preparedTimestamp = timestamp.replace(" ", "T")
    val dateTime =
        if (preparedTimestamp.contains("T")) preparedTimestamp else "${preparedTimestamp}T00:00:00"
    val timePart = dateTime.split("T")[1]
    val dateTimeZoned =
        if (timePart.contains("+") || timePart.contains("-")) dateTime
        else dateTime.removeSuffix("Z").plus("Z")
    val instant = Instant.parse(dateTimeZoned)
    return Timestamp.newBuilder().setSeconds(instant.epochSecond).setNanos(instant.nano).build()
}

fun emptyTimestamp() = timestamp {}

fun Timestamp.isEmpty() = this.seconds == 0L && this.nanos == 0

fun Timestamp.format(pattern: String) =
    toLocalDateTime().format(DateTimeFormatter.ofPattern(pattern))

fun Timestamp.isoDateTime() = toLocalDateTime().format(DateTimeFormatter.ISO_DATE_TIME)

fun Timestamp.zonedFormat(pattern: String): String {
    val zonedDateTime = ZonedDateTime.ofInstant(toInstant(), ZoneOffset.UTC)
    return zonedDateTime.format(DateTimeFormatter.ofPattern(pattern))
}

fun Timestamp.toInstant() = Instant.ofEpochSecond(this.seconds, this.nanos.toLong())

fun Timestamp.toLocalDateTime() =
    LocalDateTime.ofEpochSecond(this.seconds, this.nanos, ZoneOffset.UTC)

fun Timestamp.toLocalDate() = toLocalDateTime().toLocalDate()

fun Timestamp.toOffsetDateTime(): OffsetDateTime {
    return OffsetDateTime.ofInstant(
        Instant.ofEpochSecond(this.seconds, this.nanos.toLong()),
        ZoneOffset.UTC,
    )
}
