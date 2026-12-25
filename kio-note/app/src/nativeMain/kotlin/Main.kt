@file:OptIn(ExperimentalForeignApi::class)

import kio.async.poller.uring.LinuxUring
import kio.async.runPollEventLoop
import kio.note.noteApp
import kio.shared.KIO_NOTE_HOST
import kio.shared.KIO_NOTE_PORT
import kio.shared.withServerSocket
import kotlinx.cinterop.ExperimentalForeignApi
import platform.posix.SIGPIPE
import platform.posix.SIG_IGN
import platform.posix.signal

fun main(): Unit = runPollEventLoop(LinuxUring()) {
    signal(SIGPIPE, SIG_IGN)
    withServerSocket(KIO_NOTE_HOST, KIO_NOTE_PORT) { serverSocket ->
        noteApp(serverSocket)
    }
}
