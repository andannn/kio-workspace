package kio.auth.internal

import io.ktor.http.*
import kio.auth.AuthRepository
import kio.http.CallContext
import kio.http.appendCookie
import kio.http.requestCookies
import kio.http.respond

internal const val SESSION_TTL_SECONDS = 30L * 24 * 60 * 60

context(repo: AuthRepository)
internal suspend fun CallContext.findSessionUserId(): Long? {
    val sessionId = requestCookies()["session"]
    if (sessionId.isNullOrBlank()) return null
    return repo.findActiveUserIdBySessionId(sessionId)
}

context(repo: AuthRepository)
internal suspend fun CallContext.requirePageUserId(redirectPath: String): Long? {
    val userId = findSessionUserId()
    if (userId == null) {
        val loginLocation = "/login?redirect=${redirectPath.encodeURLParameter()}"
        respond(HttpStatusCode.Found, configHeaders = { append("Location", loginLocation) })
        return null
    }
    return userId
}

internal fun CallContext.isApiClient(): Boolean {
    val accept = requestHeaders[HttpHeaders.Accept].orEmpty()
    return accept.contains("application/json", ignoreCase = true) &&
        !accept.contains("text/html", ignoreCase = true)
}

internal suspend fun CallContext.respondAuthSuccess(
    cookie: Cookie,
    redirect: String?,
) {
    val target = redirect?.takeIf { it.isNotBlank() } ?: "/"
    if (isApiClient()) {
        respond(
            HttpStatusCode.OK,
            configHeaders = { appendCookie(cookie) },
        )
    } else {
        respond(
            HttpStatusCode.OK,
            configHeaders = {
                appendCookie(cookie)
                append("HX-Redirect", target)
            },
        )
    }
}

internal fun isValidEmail(email: String): Boolean {
    if (email.isEmpty() || email.any { it.isWhitespace() }) return false
    val atIndex = email.indexOf('@')
    if (atIndex <= 0 || atIndex != email.lastIndexOf('@')) return false
    val domain = email.substring(atIndex + 1)
    return domain.contains('.') && !domain.startsWith('.') && !domain.endsWith('.')
}

internal fun sessionCookie(
    sessionId: String,
    cookieDomain: String?,
    cookieSecure: Boolean,
    maxAge: Int,
): Cookie {
    return Cookie(
        name = "session",
        value = sessionId,
        maxAge = maxAge,
        domain = cookieDomain,
        path = "/",
        secure = cookieSecure,
        httpOnly = true,
        extensions = mapOf("SameSite" to "Lax"),
    )
}
