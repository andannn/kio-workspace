package kio.note.common

import kotlinx.io.files.Path

const val UPLOAD_DIR = "./data/uploads/"

fun imageFileName(url: String): String {
    return url.substringAfterLast("/")
}

fun imageUrlToLocalPath(url: String): String {
    return Path(UPLOAD_DIR, imageFileName(url)).toString()
}
