package kio.auth

import io.ktor.http.ContentType
import io.ktor.http.Cookie
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.Parameters
import io.ktor.http.encodeURLParameter
import io.ktor.http.formUrlEncode
import kio.auth.sdk.AuthUser
import kio.http.CallContext
import kio.http.Route
import kio.http.appendCookie
import kio.http.get
import kio.http.post
import kio.http.receiveFormParameters
import kio.http.requestCookies
import kio.http.respond
import kio.http.respondText
import kio.postgres.conn.PgConnectionPool
import kio.postgres.conn.useConnection
import kotlin.uuid.Uuid

internal const val SESSION_TTL_SECONDS = 30L * 24 * 60 * 60

fun Route.authPublicRoutes(
    pool: PgConnectionPool,
    env: AuthEnv,
    cookieSecure: Boolean = false,
) {
    get("/") { call ->
        val target = if (call.findSessionUser(pool) != null) "/account" else "/login"
        call.respond(HttpStatusCode.Found, configHeaders = { append("Location", target) })
    }

    get("/account") { call ->
        val user = call.findSessionUser(pool)
        if (user == null) {
            val loginLocation = "/login?redirect=${"/account".encodeURLParameter()}"
            call.respond(HttpStatusCode.Found, configHeaders = { append("Location", loginLocation) })
            return@get
        }
        val passkeys = pool.useConnection { it.getPasskeyCredentialsByUserId(user.userId) }
        call.authAccountPage(user, passkeys)
    }

    post("/account/passkeys/{credentialId}/delete") { call ->
        val user = call.findSessionUser(pool)
        if (user == null) {
            call.respond(HttpStatusCode.Found, configHeaders = { append("Location", "/login") })
            return@post
        }
        val credentialId = call.requestParameters["credentialId"]
        if (!credentialId.isNullOrBlank()) {
            pool.useConnection { it.deletePasskeyCredential(credentialId, user.userId) }
        }
        call.respond(HttpStatusCode.SeeOther, configHeaders = { append("Location", "/account") })
    }

    get("/login") { call ->
        val redirect = call.requestParameters["redirect"]
        call.authLoginPage(redirect = redirect)
    }

    post("/login") { call ->
        call.handleLogin(pool, env, cookieSecure)
    }

    get("/register") { call ->
        val redirect = call.requestParameters["redirect"]
        call.authRegisterPage(redirect = redirect)
    }

    post("/register") { call ->
        call.handleRegister(pool, env, cookieSecure)
    }

    post("/logout") { call ->
        call.handleLogout(pool, env, cookieSecure)
    }
}

fun Route.authInternalRoutes(pool: PgConnectionPool) {
    get("/internal/session") { call ->
        val sessionId = call.requestParameters["id"]
        if (sessionId.isNullOrBlank()) {
            call.respond(HttpStatusCode.Unauthorized)
            return@get
        }

        val user = pool.useConnection { it.findActiveUserBySessionId(sessionId) }
        if (user == null) {
            call.respond(HttpStatusCode.Unauthorized)
            return@get
        }

        val body = Parameters.build {
            append("userId", user.userId.toString())
            append("username", user.username)
            append("nickname", user.nickname)
        }.formUrlEncode()

        call.respondText(
            text = body,
            contentType = ContentType.Application.FormUrlEncoded,
            status = HttpStatusCode.OK,
        )
    }
}

private suspend fun CallContext.handleLogin(
    pool: PgConnectionPool,
    env: AuthEnv,
    cookieSecure: Boolean,
) {
    val params = receiveFormParameters()
    val username = params["username"]?.trim().orEmpty()
    val nickname = params["nickname"]?.trim()?.takeIf { it.isNotEmpty() } ?: username
    val password = params["password"].orEmpty()
    val redirect = params["redirect"]

    if (username.isEmpty() || password.isEmpty()) {
        respondAuthError(HttpStatusCode.BadRequest, "Username and password are required.") {
            authLoginPage(redirect = redirect, error = "Username and password are required.", status = HttpStatusCode.BadRequest)
        }
        return
    }

    val user = pool.useConnection { it.findUserByUsername(username) }
    if (user == null || user.status != "ACTIVE" || hashPassword(password) != user.passwordHash) {
        respondAuthError(HttpStatusCode.Unauthorized, "Invalid username or password.") {
            authLoginPage(redirect = redirect, error = "Invalid username or password.", status = HttpStatusCode.Unauthorized)
        }
        return
    }

    val sessionId = Uuid.random().toString()
    pool.useConnection { it.createSession(user.id, sessionId, SESSION_TTL_SECONDS) }

    val cookie = sessionCookie(sessionId, env.cookieDomain, cookieSecure, maxAge = SESSION_TTL_SECONDS.toInt())
    respondAuthSuccess(cookie = cookie, redirect = redirect)
}

private suspend fun CallContext.handleRegister(
    pool: PgConnectionPool,
    env: AuthEnv,
    cookieSecure: Boolean,
) {
    val params = receiveFormParameters()
    val username = params["username"]?.trim().orEmpty()
    val nickname = params["nickname"]?.trim()?.takeIf { it.isNotEmpty() } ?: username
    val password = params["password"].orEmpty()
    val confirmPassword = params["confirmPassword"].orEmpty()
    val redirect = params["redirect"]

    if (username.isEmpty() || password.isEmpty() || confirmPassword.isEmpty()) {
        respondAuthError(HttpStatusCode.BadRequest, "Please fill in all fields.") {
            authRegisterPage(redirect = redirect, error = "Please fill in all fields.", status = HttpStatusCode.BadRequest)
        }
        return
    }

    if (password != confirmPassword) {
        respondAuthError(HttpStatusCode.BadRequest, "Passwords do not match.") {
            authRegisterPage(redirect = redirect, error = "Passwords do not match.", status = HttpStatusCode.BadRequest)
        }
        return
    }

    val passwordHash = hashPassword(password)
    val user = pool.useConnection { it.createUser(username, passwordHash, nickname) }
    if (user == null) {
        respondAuthError(HttpStatusCode.Conflict, "This username is already taken.") {
            authRegisterPage(redirect = redirect, error = "This username is already taken.", status = HttpStatusCode.Conflict)
        }
        return
    }

    val sessionId = Uuid.random().toString()
    pool.useConnection { it.createSession(user.id, sessionId, SESSION_TTL_SECONDS) }

    val cookie = sessionCookie(sessionId, env.cookieDomain, cookieSecure, maxAge = SESSION_TTL_SECONDS.toInt())
    respondAuthSuccess(cookie = cookie, redirect = redirect)
}

private suspend fun CallContext.findSessionUser(pool: PgConnectionPool): AuthUser? {
    val sessionId = requestCookies()["session"]
    if (sessionId.isNullOrBlank()) return null
    return pool.useConnection { it.findActiveUserBySessionId(sessionId) }
}

private suspend fun CallContext.handleLogout(
    pool: PgConnectionPool,
    env: AuthEnv,
    cookieSecure: Boolean,
) {
    val sessionId = requestCookies()["session"]
    if (!sessionId.isNullOrBlank()) {
        pool.useConnection { it.deleteSession(sessionId) }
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

private fun CallContext.isApiClient(): Boolean {
    val accept = requestHeaders[HttpHeaders.Accept].orEmpty()
    return accept.contains("application/json", ignoreCase = true) &&
        !accept.contains("text/html", ignoreCase = true)
}

private suspend fun CallContext.respondAuthError(
    status: HttpStatusCode,
    message: String,
    renderHtml: suspend CallContext.() -> Unit,
) {
    if (isApiClient()) {
        respond(status, message)
    } else {
        renderHtml()
    }
}

private suspend fun CallContext.respondAuthSuccess(
    cookie: Cookie,
    redirect: String?,
) {
    if (isApiClient()) {
        respond(
            HttpStatusCode.OK,
            configHeaders = { appendCookie(cookie) },
        )
    } else {
        val target = redirect?.takeIf { it.isNotBlank() } ?: "/"
        respond(
            HttpStatusCode.Found,
            configHeaders = {
                appendCookie(cookie)
                append("Location", target)
            },
        )
    }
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
