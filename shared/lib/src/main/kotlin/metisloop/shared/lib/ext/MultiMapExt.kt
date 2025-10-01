package metisloop.shared.lib.ext

import io.vertx.core.MultiMap
import metisloop.shared.lib.SharedConst.BusHeader

fun MultiMap.getUserId(): String? = get(BusHeader.USER_ID)

fun MultiMap.getStreamReplyAddress(): String? = get(BusHeader.STREAM_REPLY_ADDRESS)
