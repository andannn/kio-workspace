package kio.note.util

import org.kotlincrypto.hash.sha2.SHA256

fun hashPassword(password: String): String {
    return sha256(password.encodeToByteArray()).toHexString()
}

internal fun sha256(data: ByteArray): ByteArray {
    val sha256 = SHA256()
    sha256.update(data)
    return sha256.digest()
}
