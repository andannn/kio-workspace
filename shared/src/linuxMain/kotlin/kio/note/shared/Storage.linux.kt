package kio.note.shared

import kio.async.AsyncRawSink
import kio.async.AsyncRawSource
import kio.async.io.asyncRawSink
import kio.async.io.asyncRawSource
import kio.async.poller
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.toKString
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.io.IOException
import platform.posix.*

@OptIn(ExperimentalForeignApi::class)
actual suspend fun fileSink(path: String): AsyncRawSink {
    val io = currentCoroutineContext().poller.io
    val fd = io.open(path, O_WRONLY or O_CREAT or O_TRUNC or O_CLOEXEC, 0x1A4.toUInt())

    if (fd < 0) {
        throw IOException("open failed for $path: " + (strerror(fd)?.toKString() ?: "errno=$fd"))
    }

    return io.asyncRawSink(fd)
}

@OptIn(ExperimentalForeignApi::class)
actual suspend fun removeFile(path: String, mustExist: Boolean): Boolean {
    val io = currentCoroutineContext().poller.io
    val result = io.unlink(path, 0)

    if (result < 0) {
        val errorCode = -result
        if (!mustExist && errorCode == ENOENT) return false
        val message = strerror(errorCode)?.toKString()
            ?: "errno=$errorCode"

        throw IOException("unlink failed for $path: $message")
    }
    return true
}

@OptIn(ExperimentalForeignApi::class)
actual suspend fun fileSource(path: String): AsyncRawSource {
    val io = currentCoroutineContext().poller.io
    val fd = io.open(path, O_RDONLY or O_CLOEXEC, 0x1A4.toUInt())
    if (fd < 0) {
        throw IOException("open failed for $path: " + (strerror(-fd)?.toKString() ?: "errno=${-fd}"))
    }

    return io.asyncRawSource(fd)
}
