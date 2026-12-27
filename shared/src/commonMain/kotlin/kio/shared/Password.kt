package kio.shared

import org.kotlincrypto.hash.sha2.SHA256

fun hashPassword(password: String): String {
    val digest = SHA256().digest(password.encodeToByteArray())
    return digest.joinToString("") { byte ->
        val v = byte.toInt() and 0xFF
        val hi = "0123456789abcdef"[v ushr 4]
        val lo = "0123456789abcdef"[v and 0x0F]
        "$hi$lo"
    }
}
