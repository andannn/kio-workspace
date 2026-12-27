package kio.auth

import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import kio.auth.internal.SESSION_TTL_SECONDS
import kio.auth.internal.isApiClient
import kio.auth.internal.respondAuthSuccess
import kio.auth.internal.sessionCookie
import kio.http.CallContext
import kio.http.Route
import kio.http.get
import kio.http.post
import kio.http.receiveFormParameters
import kio.http.respond
import kio.http.respondText
import kio.http.route
import kio.shared.hashPassword
import kio.shared.html
import kotlinx.html.id
import kotlinx.html.p
import kotlin.uuid.Uuid

context(repo: AuthRepository)
fun Route.registerRoutes(
    env: AuthEnv,
    cookieSecure: Boolean = false,
) {
    route("/register") {
        get { call -> call.handleRegisterPage() }
        post { call -> call.handleRegister(env, cookieSecure) }
    }
}

private suspend fun CallContext.handleRegisterPage() {
    authRegisterPage(redirect = requestParameters["redirect"])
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
        respondRegisterError(HttpStatusCode.BadRequest, "请填写所有必填项。")
        return
    }

    if ('@' in username) {
        respondRegisterError(HttpStatusCode.BadRequest, "用户名不能包含 @ 符号。")
        return
    }

    if (password != confirmPassword) {
        respondRegisterError(HttpStatusCode.BadRequest, "两次输入的密码不一致。")
        return
    }

    val passwordHash = hashPassword(password)
    val user = repo.createUser(username, passwordHash, nickname)
    if (user == null) {
        respondRegisterError(HttpStatusCode.Conflict, "该用户名已被占用。")
        return
    }

    val sessionId = Uuid.random().toString()
    repo.createSession(user.id, sessionId, SESSION_TTL_SECONDS)

    val cookie = sessionCookie(sessionId, env.cookieDomain, cookieSecure, maxAge = SESSION_TTL_SECONDS.toInt())
    respondAuthSuccess(cookie = cookie, redirect = redirect)
}

private suspend fun CallContext.respondRegisterError(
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
