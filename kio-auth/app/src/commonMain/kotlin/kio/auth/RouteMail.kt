package kio.auth

import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import kio.http.CallContext
import kio.http.Route
import kio.http.get
import kio.http.post
import kio.http.receiveFormParameters
import kio.http.respond
import kio.http.respondText
import kio.http.route
import kio.shared.html
import kotlinx.html.TagConsumer
import kotlinx.html.id
import kotlinx.html.p

context(repo: AuthRepository)
fun Route.mailRoutes(emailSender: EmailVerificationSender) {
    route("/account/email") {
        get { call -> call.handleEmailPage() }
        post("send") { call -> call.handleSendEmailCode(emailSender) }
        post("verify") { call -> call.handleVerifyEmailCode() }
    }
}

context(repo: AuthRepository)
private suspend fun CallContext.handleEmailPage() {
    val user = requirePageUser("/account/email") ?: return
    val userRow = repo.findUserById(user.userId)
    authEmailPage(
        email = userRow?.email,
        emailVerified = userRow?.emailVerified ?: false,
    )
}

context(repo: AuthRepository)
private suspend fun CallContext.handleSendEmailCode(emailSender: EmailVerificationSender) {
    val user = requirePageUser("/account/email") ?: return

    val params = receiveFormParameters()
    val email = params["email"]?.trim().orEmpty()
    if (!isValidEmail(email)) {
        respondEmailVerifyError("请输入有效的邮箱地址。")
        return
    }

    val userRow = repo.findUserById(user.userId)
    if (userRow != null && userRow.emailVerified && userRow.email.equals(email, ignoreCase = true)) {
        respondEmailVerifyError("该邮箱已完成认证，无需重复绑定。")
        return
    }

    if (repo.isEmailBoundByOtherUser(email, excludeUserId = user.userId)) {
        respondEmailVerifyError("该邮箱已被其他账号绑定。")
        return
    }

    if (repo.hasRecentEmailVerification(user.userId)) {
        respondEmailVerifyError("发送过于频繁，请 60 秒后再试。")
        return
    }

    when (val result = emailSender.sendVerificationCode(user.userId, email)) {
        SendVerificationCodeResult.Success -> respondEmailCodeSent(
            success = "验证码已发送至 $email，请查收邮箱。",
            email = email,
        )

        is SendVerificationCodeResult.Error -> respondEmailVerifyError("发送失败：${result.message}")
    }
}

context(repo: AuthRepository)
private suspend fun CallContext.handleVerifyEmailCode() {
    val user = requirePageUser("/account/email") ?: return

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

    if (repo.isEmailBoundByOtherUser(email, excludeUserId = user.userId)) {
        respondEmailVerifyError("该邮箱已被其他账号绑定。")
        return
    }

    val verified = repo.verifyAndBindEmail(user.userId, email, code)
    if (!verified) {
        respondEmailVerifyError("验证码错误或已过期，请重新获取。")
        return
    }

    respond(
        HttpStatusCode.OK,
        configHeaders = { append("HX-Redirect", "/account") },
    )
}

private fun isValidEmail(email: String): Boolean {
    if (email.isEmpty() || email.any { it.isWhitespace() }) return false
    val atIndex = email.indexOf('@')
    if (atIndex <= 0 || atIndex != email.lastIndexOf('@')) return false
    val domain = email.substring(atIndex + 1)
    return domain.contains('.') && !domain.startsWith('.') && !domain.endsWith('.')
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
