package kio.note

import kio.async.poller.select.Select
import kio.async.runPollEventLoop
import kio.shared.KIO_NOTE_HOST
import kio.shared.KIO_NOTE_PORT
import kio.shared.withServerSocket

fun main(): Unit = runPollEventLoop(Select) {
    withServerSocket(KIO_NOTE_HOST, KIO_NOTE_PORT) { serverSocket ->
        noteApp(serverSocket)
    }
}
