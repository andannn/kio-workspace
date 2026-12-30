package kio.auth.sdk

import io.ktor.http.encodeURLParameter
import io.ktor.http.parseQueryString
import kio.async.io.asAsyncConnection
import kio.async.io.buffered
import kio.async.io.connectFirstAvailable
import kio.async.io.resolveDns
import kio.async.readString
import kio.async.writeString
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.TimeMark
import kotlin.time.TimeSource

private data class SessionCacheEntry(
    val user: AuthUser,
    val expiresAt: TimeMark,
)

fun sessionVerifier(config: AuthConfig): suspend (String) -> AuthUser? {
    val mutex = Mutex()
    val cache = HashMap<String, SessionCacheEntry>()

    return { sessionId ->
        verifySession(config, sessionId, mutex, cache)
    }
}

private suspend fun verifySession(
    config: AuthConfig,
    sessionId: String,
    mutex: Mutex,
    cache: HashMap<String, SessionCacheEntry>,
): AuthUser? {
    if (sessionId.isBlank()) return null

    if (config.cacheTtl.isPositive()) {
        mutex.withLock {
            val entry = cache[sessionId]
            if (entry != null) {
                if (!entry.expiresAt.hasPassedNow()) {
                    return entry.user
                }
                cache.remove(sessionId)
            }
        }
    }

    val user = fetchSessionUser(config, sessionId) ?: return null

    if (config.cacheTtl.isPositive()) {
        mutex.withLock {
            cache[sessionId] = SessionCacheEntry(
                user = user,
                expiresAt = TimeSource.Monotonic.markNow() + config.cacheTtl,
            )
        }
    }

    return user
}

private suspend fun fetchSessionUser(config: AuthConfig, sessionId: String): AuthUser? {
    val addresses = resolveDns(config.verifyHost, config.verifyPort).getOrThrow()
    val conn = connectFirstAvailable(addresses).getOrThrow()
        .asAsyncConnection()
        .buffered()
    val rawResponse = try {
        val request = buildString {
            append("GET /internal/session?id=")
            append(sessionId.encodeURLParameter())
            append(" HTTP/1.1\r\n")
            append("Host: ")
            append(config.verifyHost)
            append(':')
            append(config.verifyPort)
            append("\r\n")
            append("Connection: close\r\n\r\n")
        }
        conn.sink.writeString(request)
        conn.sink.flush()
        conn.source.readString()
    } finally {
        conn.close()
    }

    return parseSessionResponse(rawResponse)
}

internal fun parseSessionResponse(rawResponse: String): AuthUser? {
    val headerEnd = rawResponse.indexOf("\r\n\r\n")
    if (headerEnd < 0) return null

    val statusLine = rawResponse.substring(0, headerEnd).lineSequence().firstOrNull() ?: return null
    val statusCode = statusLine.split(' ').getOrNull(1)?.toIntOrNull() ?: return null
    if (statusCode != 200) return null

    val body = rawResponse.substring(headerEnd + 4).trim()
    if (body.isEmpty()) return null

    val params = parseQueryString(body)
    val userId = params["userId"]?.toLongOrNull() ?: return null
    val username = params["username"] ?: return null
    val nickname = params["nickname"] ?: username
    return AuthUser(userId = userId, username = username, nickname = nickname)
}
