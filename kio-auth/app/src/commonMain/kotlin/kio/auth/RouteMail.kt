package kio.auth

import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import kio.http.CallContext
import kio.http.Route
import kio.http.get
import kio.http.post
import kio.http.receiveFormParameters
import kio.http.respondText
import kio.http.route
import kio.shared.EmailMessage
import kio.shared.html
import kio.shared.sendSmtpEmail
import kotlinx.html.id
import kotlinx.html.p
import kotlin.random.Random

context(repo: AuthRepository)
fun Route.mailRoutes(env: AuthEnv) {
    route("/account/email") {
        get { call -> call.handleEmailPage() }
        post("send") { call -> call.handleSendEmailCode(env) }
    }
}

context(repo: AuthRepository)
private suspend fun CallContext.handleEmailPage() {
    requirePageUser("/account/email") ?: return
    authEmailPage()
}

context(repo: AuthRepository)
private suspend fun CallContext.handleSendEmailCode(env: AuthEnv) {
    requirePageUser("/account/email") ?: return

    val params = receiveFormParameters()
    val email = params["email"]?.trim().orEmpty()
    if (!isValidEmail(email)) {
        respondEmailVerifyResult(error = "请输入有效的邮箱地址。")
        return
    }

    val code = Random.nextInt(100000, 1000000).toString()
    try {
        sendSmtpEmail(
            config = env.smtp,
            message = EmailMessage(
                to = email,
                subject = "Kio Auth 邮箱验证码",
                textBody = "你的邮箱验证码是：$code\n\n如果这不是你的操作，请忽略此邮件。",
            ),
        )
    } catch (e: Exception) {
        respondEmailVerifyResult(error = "发送失败：${e.message ?: "未知错误"}")
        return
    }

    respondEmailVerifyResult(success = "验证码已发送至 $email，请查收邮箱。")
}

private fun isValidEmail(email: String): Boolean {
    if (email.isEmpty() || email.any { it.isWhitespace() }) return false
    val atIndex = email.indexOf('@')
    if (atIndex <= 0 || atIndex != email.lastIndexOf('@')) return false
    val domain = email.substring(atIndex + 1)
    return domain.contains('.') && !domain.startsWith('.') && !domain.endsWith('.')
}

private suspend fun CallContext.respondEmailVerifyResult(
    success: String? = null,
    error: String? = null,
) {
    respondText(
        text = html {
            if (error != null) {
                p(classes = "app-error") {
                    id = "email-verify-area"
                    +error
                }
            } else if (success != null) {
                p(classes = "settings-success") {
                    id = "email-verify-area"
                    +success
                }
            }
        },
        contentType = ContentType.Text.Html,
        status = HttpStatusCode.OK,
    )
}
