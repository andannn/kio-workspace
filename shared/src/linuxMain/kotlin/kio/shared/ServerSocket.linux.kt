@file:OptIn(ExperimentalForeignApi::class)

package kio.shared

import kio.async.io.ServerSocket
import kio.async.poller
import kotlinx.cinterop.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.io.IOException
import platform.linux.inet_addr
import platform.posix.*

actual suspend fun CoroutineScope.withServerSocket(
    host: String,
    port: Int,
    backlog: Int,
    block: suspend CoroutineScope.(ServerSocket) -> Unit,
) {
    val io = currentCoroutineContext().poller.io
    val serverFd = io.socket(AF_INET, SOCK_STREAM or SOCK_NONBLOCK, 0)
    if (serverFd < 0) {
        throw IOException("Failed to create socket")
    }

    try {
        val ret = memScoped {
            val yes = alloc<IntVar> { value = 1 }
            setsockopt(serverFd, SOL_SOCKET, SO_REUSEADDR, yes.ptr, sizeOf<IntVar>().convert()).let {
                if (it < 0) return@memScoped it
            }

            val ip = inet_addr(host)
            if (ip == INADDR_NONE) {
                throw IOException("Invalid IPv4 address: $host")
            }

            val serverAddr = alloc<sockaddr_in> {
                sin_family = AF_INET.convert()
                sin_port = htons(port.convert())
                sin_addr.s_addr = ip
            }

            io.bind(serverFd, serverAddr.ptr.reinterpret(), sizeOf<sockaddr_in>().convert()).let {
                if (it < 0) return@memScoped it
            }
            io.listen(serverFd, backlog).let {
                if (it < 0) return@memScoped it
            }
            0
        }

        if (ret < 0) {
            throw IOException("Failed to bind $host:$port")
        }

        println("INFO: Listening to $host:$port")
        block(serverFd)
    } finally {
        io.close(serverFd)
    }
}
