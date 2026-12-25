package kio.note.shared

import kio.async.AsyncRawSink
import kio.async.AsyncRawSource
import kio.async.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem

const val UPLOAD_DIR = "./data/uploads/"

fun imageFileName(url: String): String {
    return url.substringAfterLast("/")
}

fun imageUrlToLocalPath(url: String): String {
    return Path(UPLOAD_DIR, imageFileName(url)).toString()
}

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
