@file:OptIn(ExperimentalForeignApi::class)

import kio.async.poller.uring.LinuxUring
import kio.async.runPollEventLoop
import kio.auth.authApp
import kio.shared.KIO_AUTH_HOST
import kio.shared.KIO_AUTH_INTERNAL_PORT
import kio.shared.KIO_AUTH_PUBLIC_PORT
import kio.shared.withServerSocket
import kotlinx.cinterop.ExperimentalForeignApi
import platform.posix.SIGPIPE
import platform.posix.SIG_IGN
import platform.posix.signal

fun main(): Unit = runPollEventLoop(LinuxUring()) {
    signal(SIGPIPE, SIG_IGN)
    withServerSocket(KIO_AUTH_HOST, KIO_AUTH_PUBLIC_PORT) { publicSocket ->
        withServerSocket(KIO_AUTH_HOST, KIO_AUTH_INTERNAL_PORT) { internalSocket ->
            authApp(
                publicSocket = publicSocket,
                internalSocket = internalSocket,
            )
        }
    }
}
