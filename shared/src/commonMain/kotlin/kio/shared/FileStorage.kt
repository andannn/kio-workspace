package kio.shared

import kio.async.AsyncRawSink
import kio.async.AsyncRawSource
import kio.async.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem

suspend fun AsyncRawSource.saveFileToPath(path: String) {
    val filePath = Path(path)

    filePath.parent?.let { parent ->
        SystemFileSystem.createDirectories(parent)
    }

    val sink = fileSink(path).buffered()
    sink.transferFrom(this)
    sink.flush()
    sink.close()
}

expect suspend fun fileSink(path: String): AsyncRawSink

expect suspend fun fileSource(path: String): AsyncRawSource

expect suspend fun removeFile(path: String, mustExist: Boolean = true): Boolean
