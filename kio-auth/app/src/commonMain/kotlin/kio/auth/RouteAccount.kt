package kio.auth

import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import kio.async.AsyncRawSource
import kio.auth.internal.encodeBase64Url
import kio.auth.internal.isApiClient
import kio.auth.internal.isValidEmail
import kio.auth.internal.requirePageUserId
import kio.auth.internal.verifyRegistrationResponse
import kio.http.CallContext
import kio.http.Route
import kio.http.delete
import kio.http.get
import kio.http.post
import kio.http.receiveFormParameters
import kio.http.receiveMultipart
import kio.http.requestCookies
import kio.http.respond
import kio.http.respondText
import kio.http.route
import kio.shared.hashPassword
import kio.shared.html
import kotlinx.html.TagConsumer
import kotlinx.html.id
import kotlinx.html.p
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.random.Random

@Serializable
private data class PasskeyItem(
    val credentialId: String,
    val label: String,
    val createdAt: String,
    val lastUsedAt: String?,
)

@Serializable
private data class RegistrationOptionsJson(
    val challenge: String,
    val rp: RpEntity,
    val user: UserEntity,
    val pubKeyCredParams: List<PubKeyCredParam>,
    val timeout: Long = 60000,
    val attestation: String = "none",
    val authenticatorSelection: AuthenticatorSelection = AuthenticatorSelection(),
    val excludeCredentials: List<ExcludeCredential> = emptyList(),
) {
    @Serializable
    data class AuthenticatorSelection(
        val residentKey: String = "required",
        val requireResidentKey: Boolean = true,
        val userVerification: String = "preferred",
    )

    @Serializable
    data class ExcludeCredential(
        val type: String,
        val id: String,
    )

    @Serializable
    data class PubKeyCredParam(val type: String, val alg: Int)

    @Serializable
    data class RpEntity(val id: String, val name: String)

    @Serializable
    data class UserEntity(val id: String, val name: String, val displayName: String)
}

context(repo: AuthRepository)
fun Route.accountRoutes(emailSender: EmailVerificationSender) {
    route("/account") {
        get { call -> call.handleAccountPage() }
        route("passkey") {
            get { call -> call.handlePasskeyPage() }
            route("register") {
                post("options") { call -> call.handlePasskeyRegisterOptions() }
                post("verify") { call -> call.handlePasskeyRegisterVerify() }
            }
            get("list") { call -> call.handlePasskeyList() }
            delete("{credentialId}") { call -> call.handlePasskeyDelete() }
        }
        route("email") {
            get { call -> call.handleEmailPage() }
            post("send") { call -> call.handleSendEmailCode(emailSender) }
            post("verify") { call -> call.handleVerifyEmailCode() }
        }
        route("nickname") {
            get { call -> call.handleNicknamePage() }
            post { call -> call.handleUpdateNickname() }
        }
        route("avatar") {
            get { call -> call.handleAvatarPage() }
            post { call -> call.handleUpdateAvatar() }
            post("reset") { call -> call.handleResetAvatar() }
            delete { call -> call.handleResetAvatar() }
        }
        route("password") {
            get { call -> call.handlePasswordPage() }
            post { call -> call.handleUpdatePassword() }
        }
    }
}

context(repo: AuthRepository)
private suspend fun CallContext.handleAccountPage() {
    val userId = requirePageUserId("/account") ?: return
    val userRow = repo.findUserById(userId)
    if (userRow == null) {
        respond(HttpStatusCode.Unauthorized)
        return
    }
    val passkeys = repo.getPasskeyCredentialsByUserId(userId)
    authAccountPage(
        userId = userRow.id,
        username = userRow.username,
        nickname = userRow.nickname,
        passkeys = passkeys,
        avatarKey = userRow.avatarKey,
        email = userRow.email,
        emailVerified = userRow.emailVerified,
        avatarUpdated = requestParameters["avatarUpdated"] == "1",
        nicknameUpdated = requestParameters["nicknameUpdated"] == "1",
        passwordUpdated = requestParameters["passwordUpdated"] == "1",
    )
}

context(repo: AuthRepository)
private suspend fun CallContext.handlePasskeyPage() {
    val userId = requirePageUserId("/account/passkey") ?: return
    val passkeys = repo.getPasskeyCredentialsByUserId(userId)
    authPasskeyPage(passkeys)
}

context(repo: AuthRepository)
private suspend fun CallContext.handlePasskeyRegisterOptions() {
    val userId = requireSessionUserId() ?: return
    val user = repo.findUserById(userId)
    if (user == null) {
        respond(HttpStatusCode.Unauthorized)
        return
    }

    val challenge = encodeBase64Url(Random.nextBytes(CHALLENGE_BYTES))
    val existingCredentials = repo.startPasskeyRegistration(user.id, challenge).map { cred ->
        RegistrationOptionsJson.ExcludeCredential(type = "public-key", id = cred.credentialId)
    }

    val options = RegistrationOptionsJson(
        challenge = challenge,
        rp = RegistrationOptionsJson.RpEntity(id = WEBAUTHN_RP_ID, name = "Kio Auth"),
        user = RegistrationOptionsJson.UserEntity(
            id = encodeBase64Url(user.id.toString().encodeToByteArray()),
            name = user.username,
            displayName = user.nickname,
        ),
        pubKeyCredParams = listOf(RegistrationOptionsJson.PubKeyCredParam(type = "public-key", alg = -7)),
        excludeCredentials = existingCredentials,
    )
    respondText(
        passkeyOptionsJson.encodeToString(options),
        contentType = ContentType.Application.Json,
        configHeaders = { append(HttpHeaders.CacheControl, "no-store") },
    )
}

context(repo: AuthRepository)
private suspend fun CallContext.handlePasskeyRegisterVerify() {
    val userId = requireSessionUserId() ?: return
    val params = receiveFormParameters()
    val challenge = params["challenge"]
    val responseJson = params["responseJson"]
    val label = params["label"]?.trim().orEmpty().take(64)
    if (challenge.isNullOrBlank() || responseJson.isNullOrBlank()) {
        respondText("请求参数无效。", status = HttpStatusCode.BadRequest)
        return
    }

    if (!repo.consumePasskeyChallenge(challenge, expectedUserId = userId)) {
        respondText("验证请求无效或已过期，请重试。", status = HttpStatusCode.BadRequest)
        return
    }

    val verified = runCatching {
        verifyRegistrationResponse(
            registrationResponseJson = responseJson,
            expectedChallenge = challenge,
            expectedRpId = WEBAUTHN_RP_ID,
            allowedOrigins = allowedOrigins(),
        )
    }.getOrElse { e ->
        respondText("Passkey 注册验证失败：${e.message}", status = HttpStatusCode.BadRequest)
        return
    }

    repo.upsertPasskeyCredential(
        credentialId = verified.credentialId,
        userId = userId,
        publicKeyX = verified.publicKeyXHex,
        publicKeyY = verified.publicKeyYHex,
        signCount = verified.signCount,
        label = label,
    )
    respond(HttpStatusCode.OK)
}

context(repo: AuthRepository)
private suspend fun CallContext.handlePasskeyList() {
    val userId = requireSessionUserId() ?: return
    val items = repo.getPasskeyCredentialsByUserId(userId).map {
        PasskeyItem(
            credentialId = it.credentialId,
            label = it.label,
            createdAt = it.createdAt,
            lastUsedAt = it.lastUsedAt,
        )
    }
    respondText(
        Json.encodeToString(items),
        contentType = ContentType.Application.Json,
        configHeaders = { append(HttpHeaders.CacheControl, "no-store") },
    )
}

context(repo: AuthRepository)
private suspend fun CallContext.handlePasskeyDelete() {
    val userId = requireSessionUserId() ?: return
    val credentialId = requestParameters["credentialId"]
    if (credentialId.isNullOrBlank()) {
        respond(HttpStatusCode.BadRequest)
        return
    }
    val deleted = repo.deletePasskeyCredential(credentialId, userId)
    if (!deleted) {
        respond(HttpStatusCode.NotFound)
        return
    }
    val passkeys = repo.getPasskeyCredentialsByUserId(userId)
    respondText(
        text = html { passkeyListItems(passkeys) },
        contentType = ContentType.Text.Html,
        status = HttpStatusCode.OK,
    )
}

context(repo: AuthRepository)
private suspend fun CallContext.requireSessionUserId(): Long? {
    val sessionId = requestCookies()["session"]
    if (sessionId.isNullOrBlank()) {
        respond(HttpStatusCode.Unauthorized)
        return null
    }
    val userId = repo.findActiveUserIdBySessionId(sessionId)
    if (userId == null) {
        respond(HttpStatusCode.Unauthorized)
        return null
    }
    return userId
}

context(repo: AuthRepository)
private suspend fun CallContext.handleEmailPage() {
    val userId = requirePageUserId("/account/email") ?: return
    val userRow = repo.findUserById(userId)
    authEmailPage(
        email = userRow?.email,
        emailVerified = userRow?.emailVerified ?: false,
    )
}

context(repo: AuthRepository)
private suspend fun CallContext.handleSendEmailCode(emailSender: EmailVerificationSender) {
    val userId = requirePageUserId("/account/email") ?: return

    val params = receiveFormParameters()
    val email = params["email"]?.trim().orEmpty()
    if (!isValidEmail(email)) {
        respondEmailVerifyError("请输入有效的邮箱地址。")
        return
    }

    val userRow = repo.findUserById(userId)
    if (userRow != null && userRow.emailVerified && userRow.email.equals(email, ignoreCase = true)) {
        respondEmailVerifyError("该邮箱已完成认证，无需重复绑定。")
        return
    }

    if (repo.isEmailBoundByOtherUser(email, excludeUserId = userId)) {
        respondEmailVerifyError("该邮箱已被其他账号绑定。")
        return
    }

    val cooldownSeconds = emailSender.cooldownSeconds()
    if (cooldownSeconds > 0 && repo.hasRecentEmailVerification(userId, cooldownSeconds = cooldownSeconds)) {
        respondEmailVerifyError("发送过于频繁，请 $cooldownSeconds 秒后再试。")
        return
    }

    when (val result = emailSender.sendVerificationCode(userId, email)) {
        SendVerificationCodeResult.Success -> respondEmailCodeSent(
            success = "验证码已发送至 $email，请查收邮箱。",
            email = email,
        )

        is SendVerificationCodeResult.Error -> respondEmailVerifyError("发送失败：${result.message}")
    }
}

context(repo: AuthRepository)
private suspend fun CallContext.handleVerifyEmailCode() {
    val userId = requirePageUserId("/account/email") ?: return

    val params = receiveFormParameters()
    val email = params["email"]?.trim().orEmpty()
    val code = params["code"]?.trim().orEmpty()
    if (!isValidEmail(email)) {
        respondEmailVerifyError("请输入有效的邮箱地址。")
        return
    }
    if (code.length != 6 || !code.all { it.isDigit() }) {
        respondEmailVerifyError("请输入 6 位数字验证码。")
        return
    }

    if (repo.isEmailBoundByOtherUser(email, excludeUserId = userId)) {
        respondEmailVerifyError("该邮箱已被其他账号绑定。")
        return
    }

    val verified = repo.verifyAndBindEmail(userId, email, code)
    if (!verified) {
        respondEmailVerifyError("验证码错误或已过期，请重新获取。")
        return
    }

    respond(
        HttpStatusCode.OK,
        configHeaders = { append("HX-Redirect", "/account") },
    )
}

private suspend fun CallContext.respondEmailVerifyError(error: String) {
    respondEmailVerifyHtml {
        p(classes = "app-error") {
            id = "email-verify-area"
            +error
        }
    }
}

private suspend fun CallContext.respondEmailCodeSent(success: String, email: String) {
    respondEmailVerifyHtml {
        p(classes = "app-error") {
            id = "email-verify-area"
        }
        emailCodeVerifyForm(email = email, hint = success)
    }
}

private suspend fun CallContext.respondEmailVerifyHtml(block: TagConsumer<*>.() -> Unit) {
    respondText(
        text = html(block),
        contentType = ContentType.Text.Html,
        status = HttpStatusCode.OK,
    )
}

private const val MAX_NICKNAME_LENGTH = 64

context(repo: AuthRepository)
private suspend fun CallContext.handleNicknamePage() {
    val userId = requirePageUserId("/account/nickname") ?: return
    val userRow = repo.findUserById(userId)
    authAccountNicknamePage(currentNickname = userRow?.nickname.orEmpty())
}

context(repo: AuthRepository)
private suspend fun CallContext.handleUpdateNickname() {
    val userId = requirePageUserId("/account/nickname") ?: return
    val params = receiveFormParameters()
    val nickname = params["nickname"]?.trim().orEmpty()

    if (nickname.isEmpty()) {
        respondAccountNicknameError("请输入昵称。")
        return
    }

    if (nickname.length > MAX_NICKNAME_LENGTH) {
        respondAccountNicknameError("昵称长度不能超过 $MAX_NICKNAME_LENGTH 个字符。")
        return
    }

    repo.updateNickname(userId, nickname)
    respond(
        HttpStatusCode.OK,
        configHeaders = { append("HX-Redirect", "/account?nicknameUpdated=1") },
    )
}

context(repo: AuthRepository)
private suspend fun CallContext.handleAvatarPage() {
    val userId = requirePageUserId("/account/avatar") ?: return
    val userRow = repo.findUserById(userId)
    if (userRow == null) {
        respond(HttpStatusCode.Unauthorized)
        return
    }
    authAccountAvatarPage(
        userId = userRow.id,
        username = userRow.username,
        nickname = userRow.nickname,
        avatarKey = userRow.avatarKey,
    )
}

context(repo: AuthRepository)
private suspend fun CallContext.handleUpdateAvatar() {
    val userId = requireSessionUserId() ?: return
    val reader = receiveMultipart()
    var avatarSource: AsyncRawSource? = null
    while (true) {
        val part = reader.nextPart() ?: break
        if (part.contentDisposition?.name == "avatar") {
            avatarSource = part.body
            break
        }
    }
    val source = avatarSource ?: run {
        respondAccountAvatarError(HttpStatusCode.BadRequest, "请选择要上传的头像图片。")
        return
    }

    when (val result = repo.updateAvatar(userId, source)) {
        is UpdateAvatarResult.Success -> {
            if (isApiClient()) {
                respondText(text = result.avatarKey, status = HttpStatusCode.OK)
            } else {
                respond(
                    HttpStatusCode.OK,
                    configHeaders = { append("HX-Redirect", "/account?avatarUpdated=1") },
                )
            }
        }

        UpdateAvatarResult.InvalidFormat -> respondAccountAvatarError(
            status = HttpStatusCode.BadRequest,
            message = "图片格式无效或处理失败。",
        )
    }
}

context(repo: AuthRepository)
private suspend fun CallContext.handleResetAvatar() {
    val userId = requireSessionUserId() ?: return
    repo.resetAvatar(userId)
    if (isApiClient()) {
        respond(HttpStatusCode.OK)
    } else {
        respond(
            HttpStatusCode.OK,
            configHeaders = { append("HX-Redirect", "/account?avatarUpdated=1") },
        )
    }
}

private suspend fun CallContext.respondAccountAvatarError(
    status: HttpStatusCode,
    message: String,
) {
    if (isApiClient()) {
        respond(status, message)
    } else {
        respondText(
            text = html {
                p(classes = "app-error") {
                    id = "avatar-error"
                    +message
                }
            },
            contentType = ContentType.Text.Html,
            status = HttpStatusCode.OK,
        )
    }
}

private suspend fun CallContext.respondAccountNicknameError(message: String) {
    respondText(
        text = html {
            p(classes = "app-error") {
                id = "nickname-error"
                +message
            }
        },
        contentType = ContentType.Text.Html,
        status = HttpStatusCode.OK,
    )
}

context(repo: AuthRepository)
private suspend fun CallContext.handlePasswordPage() {
    val userId = requirePageUserId("/account/password") ?: return
    val userRow = repo.findUserById(userId)
    authAccountPasswordPage(
        emailVerified = userRow?.emailVerified ?: false,
    )
}

context(repo: AuthRepository)
private suspend fun CallContext.handleUpdatePassword() {
    val userId = requireSessionUserId() ?: return
    val params = receiveFormParameters()
    val currentPassword = params["currentPassword"].orEmpty()
    val newPassword = params["newPassword"].orEmpty()
    val confirmPassword = params["confirmPassword"].orEmpty()

    if (currentPassword.isEmpty() || newPassword.isEmpty() || confirmPassword.isEmpty()) {
        respondAccountPasswordError(HttpStatusCode.BadRequest, "请填写所有密码字段。")
        return
    }

    if (newPassword != confirmPassword) {
        respondAccountPasswordError(HttpStatusCode.BadRequest, "两次输入的新密码不一致。")
        return
    }

    val userRow = repo.findUserById(userId)
    if (userRow == null || userRow.status != "ACTIVE") {
        respondAccountPasswordError(HttpStatusCode.Unauthorized, "账号状态异常。")
        return
    }

    if (hashPassword(currentPassword) != userRow.passwordHash) {
        respondAccountPasswordError(HttpStatusCode.Unauthorized, "当前密码错误。")
        return
    }

    if (newPassword == currentPassword) {
        respondAccountPasswordError(HttpStatusCode.BadRequest, "新密码不能与当前密码相同。")
        return
    }

    val currentSessionId = requestCookies()["session"]
    repo.updatePassword(
        userId = userId,
        newPasswordHash = hashPassword(newPassword),
        keepSessionId = currentSessionId,
    )

    if (isApiClient()) {
        respond(HttpStatusCode.OK)
    } else {
        respond(
            HttpStatusCode.OK,
            configHeaders = { append("HX-Redirect", "/account?passwordUpdated=1") },
        )
    }
}

private suspend fun CallContext.respondAccountPasswordError(
    status: HttpStatusCode,
    message: String,
) {
    if (isApiClient()) {
        respond(status, message)
    } else {
        respondText(
            text = html {
                p(classes = "app-error") {
                    id = "password-error"
                    +message
                }
            },
            contentType = ContentType.Text.Html,
            status = HttpStatusCode.OK,
        )
    }
}
