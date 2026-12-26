package kio.chat

import kio.async.poller.select.Select
import kio.async.runPollEventLoop
import kio.shared.KIO_CHAT_HOST
import kio.shared.KIO_CHAT_PORT
import kio.shared.withServerSocket

fun main(): Unit = runPollEventLoop(Select) {
    withServerSocket(KIO_CHAT_HOST, KIO_CHAT_PORT) { serverSocket ->
        chatApp(serverSocket)
    }
}
