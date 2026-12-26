@file:OptIn(ExperimentalForeignApi::class)

import kio.async.poller.uring.LinuxUring
import kio.async.runPollEventLoop
import kio.chat.chatApp
import kio.shared.KIO_CHAT_HOST
import kio.shared.KIO_CHAT_PORT
import kio.shared.withServerSocket
import kotlinx.cinterop.ExperimentalForeignApi
import platform.posix.SIGPIPE
import platform.posix.SIG_IGN
import platform.posix.signal

fun main(): Unit = runPollEventLoop(LinuxUring()) {
    signal(SIGPIPE, SIG_IGN)
    withServerSocket(KIO_CHAT_HOST, KIO_CHAT_PORT) { serverSocket ->
        chatApp(serverSocket)
    }
}
