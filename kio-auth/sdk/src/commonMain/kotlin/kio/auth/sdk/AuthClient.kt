package kio.auth.sdk

import io.ktor.http.HttpStatusCode
import io.ktor.http.encodeURLParameter
import kio.async.io.asAsyncConnection
import kio.async.io.buffered
import kio.async.io.connectFirstAvailable
import kio.async.io.resolveDns
import kio.http.client.HttpClientConnection
import kio.http.client.HttpClientConnectionPool
import kio.http.client.asHttp1ClientConnection
import kio.http.client.get
import kio.http.client.useConnection
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.serialization.json.Json
import kotlin.time.Duration.Companion.seconds

private const val DEFAULT_AUTH_POOL_CAPACITY = 8
private val DEFAULT_AUTH_POOL_MAX_IDLE_TIME = 30.seconds

interface AuthClient {
    suspend fun getSessionUser(sessionId: String): AuthUser?
}

fun AuthClient(
    config: AuthConfig,
    poolCapacity: Int = DEFAULT_AUTH_POOL_CAPACITY,
): AuthClient = AuthClient(poolCapacity = poolCapacity) {
    val addresses = resolveDns(config.verifyHost, config.verifyPort).getOrThrow()
    val socket = connectFirstAvailable(addresses).getOrThrow()
    socket.asAsyncConnection()
        .buffered()
        .asHttp1ClientConnection(hostHeader = "${config.verifyHost}:${config.verifyPort}")
}

internal fun AuthClient(
    poolCapacity: Int = DEFAULT_AUTH_POOL_CAPACITY,
    connect: suspend () -> HttpClientConnection,
): AuthClient = PooledAuthClient(
    pool = CoroutineScope(SupervisorJob()).HttpClientConnectionPool(
        capacity = poolCapacity,
        maxIdleTime = DEFAULT_AUTH_POOL_MAX_IDLE_TIME,
        newConnection = { connect() },
    ),
)

private class PooledAuthClient(
    private val pool: HttpClientConnectionPool,
) : AuthClient {

    override suspend fun getSessionUser(sessionId: String): AuthUser? {
        if (sessionId.isBlank()) return null

        val uri = "/internal/session?id=${sessionId.encodeURLParameter()}"
        val (status, body) = pool.useConnection { conn ->
            val response = conn.get(uri)
            response.status to response.readText()
        }
        if (status != HttpStatusCode.OK.value) return null
        return sessionJson.decodeFromString<AuthUser>(body)
    }
}

private val sessionJson = Json { ignoreUnknownKeys = true }
