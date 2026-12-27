package kio.auth

import kio.shared.DataSourceType
import kio.shared.EmailMessage
import kio.shared.SmtpConfig
import kio.shared.sendSmtpEmail
import kotlinx.coroutines.CancellationException
import kotlin.random.Random

private const val EMAIL_VERIFICATION_COOLDOWN_SECONDS = 60L
internal const val MAX_EMAIL_VERIFICATION_ATTEMPTS = 5

enum class EmailVerificationPurpose {
    BIND,
    LOGIN,
    PASSWORD_RESET,
}

sealed class SendVerificationCodeResult {
    data object Success : SendVerificationCodeResult()
    data class Error(val message: String) : SendVerificationCodeResult()
}

interface EmailVerificationSender {
    fun cooldownSeconds(): Long
    suspend fun sendVerificationCode(
        userId: Long,
        email: String,
        purpose: EmailVerificationPurpose = EmailVerificationPurpose.BIND,
    ): SendVerificationCodeResult
}

fun EmailVerificationSender(
    dataSource: DataSourceType,
    repo: AuthRepository,
    smtp: SmtpConfig,
): EmailVerificationSender = when (dataSource) {
    DataSourceType.LOCAL_DB -> LocalEmailVerificationSender(repo)
    DataSourceType.PRODUCTION -> SmtpEmailVerificationSender(repo, smtp)
}

private class LocalEmailVerificationSender(
    private val repo: AuthRepository,
) : EmailVerificationSender {
    override fun cooldownSeconds(): Long = 0L

    override suspend fun sendVerificationCode(
        userId: Long,
        email: String,
        purpose: EmailVerificationPurpose,
    ): SendVerificationCodeResult {
        val code = "123456"
        repo.createEmailVerification(userId, email, code, purpose.name)
        println("[LOCAL_DB] Email verification code (${purpose.name}) for $email: $code")
        return SendVerificationCodeResult.Success
    }
}

private class SmtpEmailVerificationSender(
    private val repo: AuthRepository,
    private val smtp: SmtpConfig,
) : EmailVerificationSender {
    override fun cooldownSeconds(): Long = EMAIL_VERIFICATION_COOLDOWN_SECONDS

    override suspend fun sendVerificationCode(
        userId: Long,
        email: String,
        purpose: EmailVerificationPurpose,
    ): SendVerificationCodeResult {
        val code = Random.nextInt(100000, 1000000).toString()
        repo.createEmailVerification(userId, email, code, purpose.name)
        val (subject, heading, description) = when (purpose) {
            EmailVerificationPurpose.BIND -> Triple(
                "Kio Auth 邮箱验证码",
                "邮箱验证码",
                "你正在进行邮箱认证，请在页面中输入以下验证码完成绑定：",
            )

            EmailVerificationPurpose.LOGIN -> Triple(
                "Kio Auth 登录验证码",
                "登录验证码",
                "你正在登录 Kio 账号，请在页面中输入以下验证码完成登录：",
            )

            EmailVerificationPurpose.PASSWORD_RESET -> Triple(
                "Kio Auth 重置密码验证码",
                "重置密码验证码",
                "你正在重置 Kio 账号密码，请在页面中输入以下验证码完成重置：",
            )
        }
        return try {
            sendSmtpEmail(
                config = smtp,
                message = EmailMessage(
                    to = email,
                    subject = subject,
                    textBody = "你的${heading}是：$code\n\n验证码 10 分钟内有效。如果这不是你的操作，请忽略此邮件。",
                    htmlBody = buildVerificationEmailHtml(code, subject, heading, description),
                ),
            )
            SendVerificationCodeResult.Success
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            SendVerificationCodeResult.Error(e.message ?: "未知错误")
        }
    }
}

private fun buildVerificationEmailHtml(
    code: String,
    title: String,
    heading: String,
    description: String,
): String = """
<!DOCTYPE html>
<html lang="zh-CN">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width, initial-scale=1.0">
<title>$title</title>
</head>
<body style="margin:0;padding:0;background-color:#f4f6f9;font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,'Helvetica Neue',Arial,sans-serif;color:#1f2937;">
  <table role="presentation" width="100%" cellspacing="0" cellpadding="0" style="background-color:#f4f6f9;padding:36px 16px;">
    <tr>
      <td align="center">
        <table role="presentation" width="100%" cellspacing="0" cellpadding="0" style="max-width:480px;background-color:#ffffff;border:1px solid #e5e7eb;border-radius:12px;overflow:hidden;">
          <tr>
            <td style="padding:28px 32px 24px 32px;">
              <div style="font-size:13px;font-weight:600;letter-spacing:0.04em;color:#2563eb;margin-bottom:8px;">
                KIO AUTH
              </div>
              <h1 style="margin:0 0 12px 0;font-size:20px;font-weight:600;color:#111827;line-height:1.4;">
                $heading
              </h1>
              <p style="margin:0 0 24px 0;font-size:14px;line-height:1.6;color:#4b5563;">
                $description
              </p>
              <div style="background-color:#f3f4f6;border:1px solid #e5e7eb;border-radius:10px;padding:18px 16px;text-align:center;margin-bottom:24px;">
                <span style="font-family:ui-monospace,SFMono-Regular,Menlo,Monaco,Consolas,monospace;font-size:32px;font-weight:700;letter-spacing:8px;color:#111827;padding-left:8px;">$code</span>
              </div>
              <p style="margin:0 0 8px 0;font-size:13px;line-height:1.6;color:#6b7280;">
                验证码 <strong style="color:#374151;">10 分钟</strong> 内有效，请勿泄露给他人。
              </p>
              <p style="margin:0;font-size:13px;line-height:1.6;color:#9ca3af;">
                如果这不是你的操作，请直接忽略此邮件。
              </p>
            </td>
          </tr>
        </table>
      </td>
    </tr>
  </table>
</body>
</html>
""".trimIndent()
