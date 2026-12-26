package kio.shared

import kio.async.io.AsyncConnection
import kio.async.io.buffered
import kio.async.io.openConnection
import kio.tls.withClientTls

internal actual suspend fun openTlsConnection(host: String, port: Int): AsyncConnection {
    val tlsConn = openConnection(host, port).withClientTls(host = host)
    tlsConn.handShake()
    return tlsConn.buffered()
}
