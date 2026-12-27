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
import kio.http.route
import kio.shared.html
import kotlinx.html.id
import kotlinx.html.p
import kotlin.uuid.Uuid

internal const val SESSION_TTL_SECONDS = 30L * 24 * 60 * 60

context(repo: AuthRepository)
fun Route.authPublicRoutes(
    env: AuthEnv,
    cookieSecure: Boolean = false,
) {
    get("/") { call -> call.handleRoot() }

    route("/account") {
        get { call -> call.handleAccountPage() }
        get("passkey") { call -> call.handlePasskeyPage() }
    }

    route("/login") {
        get { call -> call.handleLoginPage() }
        post { call -> call.handleLogin(env, cookieSecure) }
    }

    route("/register") {
        get { call -> call.handleRegisterPage() }
        post { call -> call.handleRegister(env, cookieSecure) }
    }

    post("/logout") { call -> call.handleLogout(env, cookieSecure) }
}

context(repo: AuthRepository)
fun Route.authInternalRoutes() {
    get("/internal/session") { call ->
        val sessionId = call.requestParameters["id"]
        if (sessionId.isNullOrBlank()) {
            call.respond(HttpStatusCode.Unauthorized)
            return@get
        }

        val user = repo.findActiveUserBySessionId(sessionId)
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

context(repo: AuthRepository)
private suspend fun CallContext.handleRoot() {
    val target = if (findSessionUser() != null) "/account" else "/login"
    respond(HttpStatusCode.Found, configHeaders = { append("Location", target) })
}

context(repo: AuthRepository)
private suspend fun CallContext.handleAccountPage() {
    val user = requirePageUser("/account") ?: return
    val userRow = repo.findUserById(user.userId)
    val passkeys = repo.getPasskeyCredentialsByUserId(user.userId)
    authAccountPage(
        user = user,
        passkeys = passkeys,
        email = userRow?.email,
        emailVerified = userRow?.emailVerified ?: false,
    )
}

context(repo: AuthRepository)
private suspend fun CallContext.handlePasskeyPage() {
    val user = requirePageUser("/account/passkey") ?: return
    val passkeys = repo.getPasskeyCredentialsByUserId(user.userId)
    authPasskeyPage(passkeys)
}

private suspend fun CallContext.handleLoginPage() {
    authLoginPage(redirect = requestParameters["redirect"])
}

private suspend fun CallContext.handleRegisterPage() {
    authRegisterPage(redirect = requestParameters["redirect"])
}

context(repo: AuthRepository)
private suspend fun CallContext.handleLogin(
    env: AuthEnv,
    cookieSecure: Boolean,
) {
    val params = receiveFormParameters()
    val username = params["username"]?.trim().orEmpty()
    val password = params["password"].orEmpty()
    val redirect = params["redirect"]

    if (username.isEmpty() || password.isEmpty()) {
        respondAuthError(HttpStatusCode.BadRequest, "请输入用户名和密码。")
        return
    }

    val user = repo.findUserByUsername(username)
    if (user == null || user.status != "ACTIVE" || hashPassword(password) != user.passwordHash) {
        respondAuthError(HttpStatusCode.Unauthorized, "用户名或密码错误。")
        return
    }

    val sessionId = Uuid.random().toString()
    repo.createSession(user.id, sessionId, SESSION_TTL_SECONDS)

    val cookie = sessionCookie(sessionId, env.cookieDomain, cookieSecure, maxAge = SESSION_TTL_SECONDS.toInt())
    respondAuthSuccess(cookie = cookie, redirect = redirect)
}

context(repo: AuthRepository)
private suspend fun CallContext.handleRegister(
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
        respondAuthError(HttpStatusCode.BadRequest, "请填写所有必填项。")
        return
    }

    if (password != confirmPassword) {
        respondAuthError(HttpStatusCode.BadRequest, "两次输入的密码不一致。")
        return
    }

    val passwordHash = hashPassword(password)
    val user = repo.createUser(username, passwordHash, nickname)
    if (user == null) {
        respondAuthError(HttpStatusCode.Conflict, "该用户名已被占用。")
        return
    }

    val sessionId = Uuid.random().toString()
    repo.createSession(user.id, sessionId, SESSION_TTL_SECONDS)

    val cookie = sessionCookie(sessionId, env.cookieDomain, cookieSecure, maxAge = SESSION_TTL_SECONDS.toInt())
    respondAuthSuccess(cookie = cookie, redirect = redirect)
}

context(repo: AuthRepository)
private suspend fun CallContext.findSessionUser(): AuthUser? {
    val sessionId = requestCookies()["session"]
    if (sessionId.isNullOrBlank()) return null
    return repo.findActiveUserBySessionId(sessionId)
}

context(repo: AuthRepository)
internal suspend fun CallContext.requirePageUser(redirectPath: String): AuthUser? {
    val user = findSessionUser()
    if (user == null) {
        val loginLocation = "/login?redirect=${redirectPath.encodeURLParameter()}"
        respond(HttpStatusCode.Found, configHeaders = { append("Location", loginLocation) })
        return null
    }
    return user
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

private fun CallContext.isApiClient(): Boolean {
    val accept = requestHeaders[HttpHeaders.Accept].orEmpty()
    return accept.contains("application/json", ignoreCase = true) &&
        !accept.contains("text/html", ignoreCase = true)
}

private suspend fun CallContext.respondAuthError(
    status: HttpStatusCode,
    message: String,
) {
    if (isApiClient()) {
        respond(status, message)
    } else {
        respondText(
            text = html {
                p(classes = "app-error") {
                    id = "auth-error"
                    +message
                }
            },
            contentType = ContentType.Text.Html,
            status = HttpStatusCode.OK,
        )
    }
}

private suspend fun CallContext.respondAuthSuccess(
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
