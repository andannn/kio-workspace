package kio.shared

data class DefaultUserAvatar(
    val initial: String,
    val backgroundColorHex: String,
    val backgroundColorArgb: Long,
)

private val DefaultAvatarColors = listOf(
    0xFF5C6BC0L to "#5C6BC0", // Indigo
    0xFF42A5F5L to "#42A5F5", // Blue
    0xFF26A69AL to "#26A69A", // Teal
    0xFF66BB6AL to "#66BB6A", // Green
    0xFFFFA726L to "#FFA726", // Orange
    0xFFFF7043L to "#FF7043", // Deep Orange
    0xFFAB47BCL to "#AB47BC", // Purple
    0xFFEC407AL to "#EC407A", // Pink
    0xFF78909CL to "#78909C", // Blue Grey
)

fun defaultUserAvatar(name: String, key: Any? = null): DefaultUserAvatar {
    val initial = firstAvatarInitial(name)
    val rawHash = key?.hashCode() ?: name.hashCode()
    val index = (rawHash and 0x7fffffff) % DefaultAvatarColors.size
    val (argb, hex) = DefaultAvatarColors[index]
    return DefaultUserAvatar(
        initial = initial,
        backgroundColorHex = hex,
        backgroundColorArgb = argb,
    )
}

private fun firstAvatarInitial(name: String): String {
    val trimmed = name.trim()
    if (trimmed.isEmpty()) return "?"
    val first = trimmed[0]
    return if (first.isHighSurrogate() && trimmed.length > 1 && trimmed[1].isLowSurrogate()) {
        trimmed.substring(0, 2)
    } else {
        first.uppercaseChar().toString()
    }
}
