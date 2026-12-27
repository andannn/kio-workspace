package kio.auth

import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import kio.auth.internal.SESSION_TTL_SECONDS
import kio.auth.internal.WebAuthnAuthenticationResponse
import kio.auth.internal.encodeBase64Url
import kio.auth.internal.isApiClient
import kio.auth.internal.isValidEmail
import kio.auth.internal.respondAuthSuccess
import kio.auth.internal.sessionCookie
import kio.auth.internal.verifyAuthenticationResponse
import kio.auth.internal.webAuthnJson
import kio.http.CallContext
import kio.http.Route
import kio.http.appendCookie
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
import kotlinx.serialization.Serializable
import kotlin.random.Random
import kotlin.uuid.Uuid

@Serializable
private data class AuthenticationOptionsJson(
    val challenge: String,
    val rpId: String,
    val timeout: Long = 60000,
    val userVerification: String = "preferred",
    val allowCredentials: List<AllowCredential> = emptyList(),
) {
    @Serializable
    data class AllowCredential(
        val type: String,
        val id: String,
    )
}

context(repo: AuthRepository)
fun Route.loginRoutes(
    env: AuthEnv,
    emailSender: EmailVerificationSender,
    cookieSecure: Boolean = false,
) {
    route("/login") {
        get { call -> call.handleLoginPage() }
        post { call -> call.handleLogin(env, cookieSecure) }

        route("email") {
            get { call -> call.handleEmailLoginPage() }
            post("send") { call -> call.handleEmailLoginSend(emailSender) }
            post("verify") { call -> call.handleEmailLoginVerify(env, cookieSecure) }
        }

        route("passkey") {
            get { call -> call.handlePasskeyLoginPage() }
            post("options") { call -> call.handlePasskeyLoginOptions() }
            post("verify") { call -> call.handlePasskeyLoginVerify(env, cookieSecure) }
        }
    }
}

private suspend fun CallContext.handleLoginPage() {
    authLoginPage(
        redirect = requestParameters["redirect"],
        resetSuccess = requestParameters["reset"] == "1",
    )
}

private suspend fun CallContext.handleEmailLoginPage() {
    authEmailLoginPage(redirect = requestParameters["redirect"])
}

private suspend fun CallContext.handlePasskeyLoginPage() {
    authPasskeyLoginPage(redirect = requestParameters["redirect"])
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
        respondLoginError(HttpStatusCode.BadRequest, "请输入用户名/邮箱和密码。")
        return
    }

    val user = if ('@' in username) {
        repo.findUserByVerifiedEmail(username)
    } else {
        repo.findUserByUsername(username)
    }
    if (user == null || user.status != "ACTIVE" || hashPassword(password) != user.passwordHash) {
        respondLoginError(HttpStatusCode.Unauthorized, "用户名/邮箱或密码错误。")
        return
    }

    val sessionId = Uuid.random().toString()
    repo.createSession(user.id, sessionId, SESSION_TTL_SECONDS)

    val cookie = sessionCookie(sessionId, env.cookieDomain, cookieSecure, maxAge = SESSION_TTL_SECONDS.toInt())
    respondAuthSuccess(cookie = cookie, redirect = redirect)
}

context(repo: AuthRepository)
private suspend fun CallContext.handleEmailLoginSend(emailSender: EmailVerificationSender) {
    val params = receiveFormParameters()
    val email = params["email"]?.trim().orEmpty()
    val redirect = params["redirect"]

    if (!isValidEmail(email)) {
        respondLoginError(HttpStatusCode.BadRequest, "请输入有效的邮箱地址。")
        return
    }

    val user = repo.findUserByVerifiedEmail(email)
    if (user == null || user.status != "ACTIVE") {
        respondLoginError(HttpStatusCode.NotFound, "该邮箱未绑定已启用账号。")
        return
    }

    val cooldownSeconds = emailSender.cooldownSeconds()
    if (cooldownSeconds > 0 && repo.hasRecentEmailVerification(user.id, cooldownSeconds = cooldownSeconds)) {
        respondLoginError(
            HttpStatusCode.TooManyRequests,
            "发送过于频繁，请 $cooldownSeconds 秒后再试。",
        )
        return
    }

    when (val result = emailSender.sendVerificationCode(user.id, email, EmailVerificationPurpose.LOGIN)) {
        SendVerificationCodeResult.Success -> {
            if (isApiClient()) {
                respond(HttpStatusCode.OK)
            } else {
                respondText(
                    text = html {
                        p(classes = "app-error") {
                            id = "auth-error"
                        }
                        emailLoginVerifyForm(
                            email = email,
                            hint = "验证码已发送至 $email，请查收邮箱。",
                            redirect = redirect,
                        )
                    },
                    contentType = ContentType.Text.Html,
                    status = HttpStatusCode.OK,
                )
            }
        }

        is SendVerificationCodeResult.Error -> {
            respondLoginError(HttpStatusCode.InternalServerError, "发送失败：${result.message}")
        }
    }
}

context(repo: AuthRepository)
private suspend fun CallContext.handleEmailLoginVerify(
    env: AuthEnv,
    cookieSecure: Boolean,
) {
    val params = receiveFormParameters()
    val email = params["email"]?.trim().orEmpty()
    val code = params["code"]?.trim().orEmpty()
    val redirect = params["redirect"]

    if (!isValidEmail(email)) {
        respondLoginError(HttpStatusCode.BadRequest, "请输入有效的邮箱地址。")
        return
    }

    if (code.length != 6 || !code.all { it.isDigit() }) {
        respondLoginError(HttpStatusCode.BadRequest, "请输入 6 位数字验证码。")
        return
    }

    val user = repo.findUserByVerifiedEmail(email)
    if (user == null || user.status != "ACTIVE") {
        respondLoginError(HttpStatusCode.Unauthorized, "邮箱或验证码无效。")
        return
    }

    if (!repo.verifyEmailLoginCode(user.id, email, code)) {
        respondLoginError(HttpStatusCode.Unauthorized, "验证码错误或已过期，请重新获取。")
        return
    }

    val sessionId = Uuid.random().toString()
    repo.createSession(user.id, sessionId, SESSION_TTL_SECONDS)

    val cookie = sessionCookie(sessionId, env.cookieDomain, cookieSecure, maxAge = SESSION_TTL_SECONDS.toInt())
    respondAuthSuccess(cookie = cookie, redirect = redirect)
}

context(repo: AuthRepository)
private suspend fun CallContext.handlePasskeyLoginOptions() {
    val challenge = encodeBase64Url(Random.nextBytes(CHALLENGE_BYTES))
    repo.createPasskeyChallenge(challenge, userId = null)
    val options = AuthenticationOptionsJson(
        challenge = challenge,
        rpId = WEBAUTHN_RP_ID,
    )
    respondText(
        passkeyOptionsJson.encodeToString(options),
        contentType = ContentType.Application.Json,
        configHeaders = { append(HttpHeaders.CacheControl, "no-store") },
    )
}

context(repo: AuthRepository)
private suspend fun CallContext.handlePasskeyLoginVerify(
    env: AuthEnv,
    cookieSecure: Boolean,
) {
    val params = receiveFormParameters()
    val challenge = params["challenge"]
    val responseJson = params["responseJson"]
    if (challenge.isNullOrBlank() || responseJson.isNullOrBlank()) {
        respondText("请求参数无效。", status = HttpStatusCode.BadRequest)
        return
    }

    if (!repo.consumePasskeyChallenge(challenge)) {
        respondText("验证请求无效或已过期，请重试。", status = HttpStatusCode.Unauthorized)
        return
    }

    val authResponse = runCatching {
        webAuthnJson.decodeFromString<WebAuthnAuthenticationResponse>(responseJson)
    }.getOrNull()
    if (authResponse == null) {
        respondText("身份验证响应无效。", status = HttpStatusCode.BadRequest)
        return
    }

    val stored = repo.getPasskeyCredentialById(authResponse.id)
    if (stored == null) {
        respondText("未找到对应的 Passkey 凭据。", status = HttpStatusCode.Unauthorized)
        return
    }

    val newSignCount = runCatching {
        verifyAuthenticationResponse(
            authResponse = authResponse,
            expectedChallenge = challenge,
            expectedRpId = WEBAUTHN_RP_ID,
            publicKeyXHex = stored.publicKeyX,
            publicKeyYHex = stored.publicKeyY,
            previousSignCount = stored.signCount,
            allowedOrigins = allowedOrigins(),
        )
    }.getOrElse { e ->
        respondText("Passkey 验证失败：${e.message}", status = HttpStatusCode.Unauthorized)
        return
    }

    val updatedSignCount = maxOf(stored.signCount, newSignCount)
    val sessionId = Uuid.random().toString()
    repo.completePasskeyLogin(
        credentialId = stored.credentialId,
        signCount = updatedSignCount,
        userId = stored.userId,
        sessionId = sessionId,
        ttlSeconds = SESSION_TTL_SECONDS,
    )

    respond(
        HttpStatusCode.OK,
        configHeaders = {
            appendCookie(sessionCookie(sessionId, env.cookieDomain, cookieSecure, maxAge = SESSION_TTL_SECONDS.toInt()))
        },
    )
}

private suspend fun CallContext.respondLoginError(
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
