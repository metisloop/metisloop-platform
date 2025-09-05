package metisloop.shared.lib.ext

import io.grpc.Metadata

fun io.grpc.Metadata.getValue(name: String): String? =
    get(io.grpc.Metadata.Key.of(name, Metadata.ASCII_STRING_MARSHALLER))
