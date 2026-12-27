package kio.auth

import io.ktor.http.HttpStatusCode
import kio.auth.internal.isApiClient
import kio.auth.internal.sessionCookie
import kio.http.CallContext
import kio.http.Route
import kio.http.appendCookie
import kio.http.post
import kio.http.requestCookies
import kio.http.respond

context(repo: AuthRepository)
fun Route.logoutRoutes(
    env: AuthEnv,
    cookieSecure: Boolean = false,
) {
    post("/logout") { call -> call.handleLogout(env, cookieSecure) }
}

context(repo: AuthRepository)
private suspend fun CallContext.handleLogout(
    env: AuthEnv,
    cookieSecure: Boolean,
) {
    val sessionId = requestCookies()["session"]
    if (!sessionId.isNullOrBlank()) {
        repo.deleteSession(sessionId)
    }

    val clearedCookie = sessionCookie("", env.cookieDomain, cookieSecure, maxAge = 0)
    if (isApiClient()) {
        respond(
            HttpStatusCode.OK,
            configHeaders = { appendCookie(clearedCookie) },
        )
    } else {
        respond(
            HttpStatusCode.Found,
            configHeaders = {
                appendCookie(clearedCookie)
                append("Location", "/login")
            },
        )
    }
}
