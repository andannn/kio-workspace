package kio.draw

import kio.async.poller.select.Select
import kio.async.runPollEventLoop
import kio.shared.KIO_DRAW_HOST
import kio.shared.KIO_DRAW_PORT
import kio.shared.withServerSocket

fun main(): Unit = runPollEventLoop(Select) {
    withServerSocket(KIO_DRAW_HOST, KIO_DRAW_PORT) { serverSocket ->
        drawApp(serverSocket)
    }
}
