package kio.shared

import kio.async.io.ServerSocket
import kio.async.io.serverSocket
import kio.async.poller
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.currentCoroutineContext
import java.net.InetSocketAddress
import java.net.StandardSocketOptions
import java.nio.channels.ServerSocketChannel

actual suspend fun CoroutineScope.withServerSocket(
    host: String,
    port: Int,
    backlog: Int,
    block: suspend CoroutineScope.(ServerSocket) -> Unit,
) {
    val io = currentCoroutineContext().poller.io
    val channel = ServerSocketChannel.open()
    try {
        channel.configureBlocking(false)
        channel.setOption(StandardSocketOptions.SO_REUSEADDR, true)
        println("INFO: Listening to $host:$port")
        channel.bind(InetSocketAddress(host, port), backlog)
        block(io.serverSocket(channel))
    } finally {
        channel.close()
    }
}
