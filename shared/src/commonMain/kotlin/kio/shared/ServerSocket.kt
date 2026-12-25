package kio.shared

import kio.async.io.ServerSocket
import kotlinx.coroutines.CoroutineScope

expect suspend fun CoroutineScope.withServerSocket(
    host: String,
    port: Int,
    backlog: Int = 128,
    block: suspend CoroutineScope.(ServerSocket) -> Unit,
)
