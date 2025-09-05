package metisloop.shared.lib.ext

inline fun <reified T : Any> isStringType(): Boolean = T::class == String::class

inline fun <reified T : Any> isUnit(): Boolean = T::class == Unit::class
