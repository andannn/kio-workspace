package kio.auth

import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.encodeURLParameter
import kio.auth.internal.ResetPasswordResult
import kio.auth.internal.isApiClient
import kio.auth.internal.isValidEmail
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

context(repo: AuthRepository)
fun Route.passwordResetRoutes(emailSender: EmailVerificationSender) {
    route("/password/reset") {
        get { call -> call.handlePasswordResetPage() }
        post("send") { call -> call.handlePasswordResetSend(emailSender) }
        post("confirm") { call -> call.handlePasswordResetConfirm() }
    }
}

private suspend fun CallContext.handlePasswordResetPage() {
    authPasswordResetPage(redirect = requestParameters["redirect"])
}

context(repo: AuthRepository)
private suspend fun CallContext.handlePasswordResetSend(emailSender: EmailVerificationSender) {
    val params = receiveFormParameters()
    val email = params["email"]?.trim().orEmpty()
    val redirect = params["redirect"]

    if (!isValidEmail(email)) {
        respondPasswordResetError(HttpStatusCode.BadRequest, "请输入有效的邮箱地址。")
        return
    }

    val user = repo.findUserByVerifiedEmail(email)
    if (user == null || user.status != "ACTIVE") {
        respondPasswordResetError(HttpStatusCode.NotFound, "该邮箱未绑定已启用账号。")
        return
    }

    val cooldownSeconds = emailSender.cooldownSeconds()
    if (
        cooldownSeconds > 0 &&
        repo.hasRecentEmailVerification(
            userId = user.id,
            cooldownSeconds = cooldownSeconds,
            purpose = EmailVerificationPurpose.PASSWORD_RESET.name,
        )
    ) {
        respondPasswordResetError(
            HttpStatusCode.TooManyRequests,
            "发送过于频繁，请 $cooldownSeconds 秒后再试。",
        )
        return
    }

    when (val result = emailSender.sendVerificationCode(user.id, email, EmailVerificationPurpose.PASSWORD_RESET)) {
        SendVerificationCodeResult.Success -> {
            if (isApiClient()) {
                respond(HttpStatusCode.OK)
            } else {
                respondText(
                    text = html {
                        p(classes = "app-error") {
                            id = "auth-error"
                        }
                        passwordResetConfirmForm(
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
            respondPasswordResetError(HttpStatusCode.InternalServerError, "发送失败：${result.message}")
        }
    }
}

context(repo: AuthRepository)
private suspend fun CallContext.handlePasswordResetConfirm() {
    val params = receiveFormParameters()
    val email = params["email"]?.trim().orEmpty()
    val code = params["code"]?.trim().orEmpty()
    val newPassword = params["newPassword"].orEmpty()
    val confirmPassword = params["confirmPassword"].orEmpty()
    val redirect = params["redirect"]

    if (!isValidEmail(email)) {
        respondPasswordResetError(HttpStatusCode.BadRequest, "请输入有效的邮箱地址。")
        return
    }

    if (code.length != 6 || !code.all { it.isDigit() }) {
        respondPasswordResetError(HttpStatusCode.BadRequest, "请输入 6 位数字验证码。")
        return
    }

    if (newPassword.isEmpty() || confirmPassword.isEmpty()) {
        respondPasswordResetError(HttpStatusCode.BadRequest, "请输入新密码并确认。")
        return
    }

    if (newPassword != confirmPassword) {
        respondPasswordResetError(HttpStatusCode.BadRequest, "两次输入的密码不一致。")
        return
    }

    val user = repo.findUserByVerifiedEmail(email)
    if (user == null || user.status != "ACTIVE") {
        respondPasswordResetError(HttpStatusCode.Unauthorized, "邮箱或验证码无效。")
        return
    }

    val resetResult = repo.resetPasswordWithEmailCode(
        userId = user.id,
        email = email,
        code = code,
        newPasswordHash = hashPassword(newPassword),
    )

    when (resetResult) {
        ResetPasswordResult.Success -> {
            if (isApiClient()) {
                respond(HttpStatusCode.OK)
            } else {
                val target = if (redirect.isNullOrBlank()) {
                    "/login?reset=1"
                } else {
                    "/login?reset=1&redirect=${redirect.encodeURLParameter()}"
                }
                respond(
                    HttpStatusCode.OK,
                    configHeaders = { append("HX-Redirect", target) },
                )
            }
        }

        ResetPasswordResult.ExpiredOrMissing -> {
            respondPasswordResetError(HttpStatusCode.Unauthorized, "验证码已过期或不存在，请重新获取。")
        }

        ResetPasswordResult.InvalidCode -> {
            respondPasswordResetError(HttpStatusCode.Unauthorized, "验证码错误，请重试。")
        }

        ResetPasswordResult.TooManyAttempts -> {
            respondPasswordResetError(HttpStatusCode.TooManyRequests, "错误次数过多，请重新获取验证码。")
        }
    }
}

private suspend fun CallContext.respondPasswordResetError(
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
