package kio.shared

import kio.async.AsyncSource
import kio.async.io.asAsyncConnection
import kio.async.io.buffered
import kio.async.io.connectFirstAvailable
import kio.async.io.resolveDns
import kio.async.writeString
import kio.tls.withClientTls
import kotlinx.io.Buffer
import kotlinx.io.IOException
import kotlinx.io.readString
import kotlin.io.encoding.Base64

data class SmtpConfig(
    val host: String,
    val port: Int = 465,
    val username: String,
    val password: String,
    val fromEmail: String = username,
    val fromName: String? = null,
    val ehloDomain: String = "localhost",
)

data class EmailMessage(
    val to: String,
    val subject: String,
    val textBody: String,
    val htmlBody: String? = null,
)

class SmtpException(message: String, cause: Throwable? = null) : IOException(message, cause)

/**
 * Sends an email over implicit TLS (SMTP port 465) using `AUTH PLAIN`.
 */
suspend fun sendSmtpEmail(config: SmtpConfig, message: EmailMessage) {
    requireSingleLine(config.fromEmail, "fromEmail")
    requireSingleLine(message.to, "to")
    requireSingleLine(message.subject, "subject")
    config.fromName?.let { requireSingleLine(it, "fromName") }

    val addresses = resolveDns(config.host, config.port).getOrThrow()
    val tlsConn = connectFirstAvailable(addresses).getOrThrow()
        .asAsyncConnection()
        .withClientTls(host = config.host)
    tlsConn.handShake()
    val conn = tlsConn.buffered()

    try {
        suspend fun expect(vararg expectedCodes: Int) {
            val (code, response) = readSmtpResponse(conn.source)
            if (code !in expectedCodes) {
                throw SmtpException("SMTP error ($code): $response")
            }
        }

        suspend fun sendCommand(command: String, vararg expectedCodes: Int) {
            conn.sink.writeString(command)
            conn.sink.writeString("\r\n")
            conn.sink.flush()
            expect(*expectedCodes)
        }

        expect(220)
        sendCommand("EHLO ${config.ehloDomain}", 250)

        val authToken = Base64.encode("\u0000${config.username}\u0000${config.password}".encodeToByteArray())
        sendCommand("AUTH PLAIN $authToken", 235)

        sendCommand("MAIL FROM:<${config.fromEmail}>", 250)
        sendCommand("RCPT TO:<${message.to}>", 250, 251)
        sendCommand("DATA", 354)

        conn.sink.writeString(buildMimeMessage(config, message))
        conn.sink.writeString("\r\n.\r\n")
        conn.sink.flush()
        expect(250)

        runCatching {
            conn.sink.writeString("QUIT\r\n")
            conn.sink.flush()
        }
    } finally {
        conn.close()
    }
}

internal fun buildMimeMessage(config: SmtpConfig, message: EmailMessage): String = buildString {
    val fromHeader = if (config.fromName.isNullOrBlank()) {
        "<${config.fromEmail}>"
    } else {
        "${encodeUtf8Header(config.fromName)} <${config.fromEmail}>"
    }

    append("From: ").append(fromHeader).append("\r\n")
    append("To: <").append(message.to).append(">\r\n")
    append("Subject: ").append(encodeUtf8Header(message.subject)).append("\r\n")
    append("MIME-Version: 1.0\r\n")

    val html = message.htmlBody
    if (html == null) {
        append("Content-Type: text/plain; charset=UTF-8\r\n")
        append("Content-Transfer-Encoding: base64\r\n")
        append("\r\n")
        append(encodeBase64Body(message.textBody))
    } else {
        val boundary = "kio-alt-boundary-9f3a7c"
        append("Content-Type: multipart/alternative; boundary=\"").append(boundary).append("\"\r\n")
        append("\r\n")
        append("--").append(boundary).append("\r\n")
        append("Content-Type: text/plain; charset=UTF-8\r\n")
        append("Content-Transfer-Encoding: base64\r\n")
        append("\r\n")
        append(encodeBase64Body(message.textBody))
        append("\r\n--").append(boundary).append("\r\n")
        append("Content-Type: text/html; charset=UTF-8\r\n")
        append("Content-Transfer-Encoding: base64\r\n")
        append("\r\n")
        append(encodeBase64Body(html))
        append("\r\n--").append(boundary).append("--")
    }
}

internal suspend fun readSmtpResponse(source: AsyncSource): Pair<Int, String> {
    val lines = mutableListOf<String>()
    while (true) {
        val line = readSmtpLine(source)
        lines.add(line)
        val isLast = line.length < 4 || line[3] != '-'
        if (isLast) {
            val code = line.take(3).toIntOrNull()
                ?: throw SmtpException("Invalid SMTP response: $line")
            return code to lines.joinToString("\n")
        }
    }
}

private suspend fun readSmtpLine(source: AsyncSource): String {
    val buffer = Buffer()
    while (true) {
        val b = source.readByte()
        if (b == '\n'.code.toByte()) break
        if (b != '\r'.code.toByte()) {
            buffer.writeByte(b)
        }
    }
    return buffer.readString()
}

private fun encodeUtf8Header(value: String): String =
    "=?UTF-8?B?${Base64.encode(value.encodeToByteArray())}?="

private fun encodeBase64Body(text: String): String {
    val encoded = Base64.encode(text.encodeToByteArray())
    return encoded.chunked(76).joinToString("\r\n")
}

private fun requireSingleLine(value: String, fieldName: String) {
    require('\r' !in value && '\n' !in value) {
        "$fieldName must not contain CR or LF"
    }
}
