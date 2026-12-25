package kio.auth

import kio.async.poller.select.Select
import kio.async.runPollEventLoop
import kio.shared.KIO_AUTH_HOST
import kio.shared.KIO_AUTH_INTERNAL_PORT
import kio.shared.KIO_AUTH_PUBLIC_PORT
import kio.shared.withServerSocket

fun main(): Unit = runPollEventLoop(Select) {
    withServerSocket(KIO_AUTH_HOST, KIO_AUTH_PUBLIC_PORT) { publicSocket ->
        withServerSocket(KIO_AUTH_HOST, KIO_AUTH_INTERNAL_PORT) { internalSocket ->
            authApp(
                publicSocket = publicSocket,
                internalSocket = internalSocket,
            )
        }
    }
}
