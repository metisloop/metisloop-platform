package metisloop.shared.lib.ext

import com.google.protobuf.ByteString

fun ByteArray.toByteString() = ByteString.copyFrom(this)
