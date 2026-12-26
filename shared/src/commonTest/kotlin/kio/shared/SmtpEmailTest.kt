package kio.shared

import kio.async.AsyncRawSource
import kio.async.buffered
import kotlinx.coroutines.runBlocking
import kotlinx.io.Buffer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class SmtpEmailTest {
    @Test
    fun buildPlainTextMimeMessage() {
        val config = SmtpConfig(
            host = "smtp.example.com",
            username = "sender@example.com",
            password = "secret",
            fromName = "Kio Auth",
        )
        val message = EmailMessage(
            to = "user@example.com",
            subject = "邮箱验证码",
            textBody = "你的验证码是 123456",
        )

        val mime = buildMimeMessage(config, message)
        assertTrue(mime.contains("From: =?UTF-8?B?"))
        assertTrue(mime.contains("<sender@example.com>"))
        assertTrue(mime.contains("To: <user@example.com>"))
        assertTrue(mime.contains("Subject: =?UTF-8?B?"))
        assertTrue(mime.contains("Content-Type: text/plain; charset=UTF-8"))
        assertTrue(mime.contains("Content-Transfer-Encoding: base64"))
    }

    @Test
    fun buildMultipartMimeMessage() {
        val config = SmtpConfig(
            host = "smtp.example.com",
            username = "sender@example.com",
            password = "secret",
        )
        val message = EmailMessage(
            to = "user@example.com",
            subject = "Verify",
            textBody = "Code: 123456",
            htmlBody = "<p>Code: <b>123456</b></p>",
        )

        val mime = buildMimeMessage(config, message)
        assertTrue(mime.contains("Content-Type: multipart/alternative;"))
        assertTrue(mime.contains("Content-Type: text/plain; charset=UTF-8"))
        assertTrue(mime.contains("Content-Type: text/html; charset=UTF-8"))
    }

    @Test
    fun readMultilineSmtpResponse() = runBlocking {
        val raw = "250-smtp.example.com\r\n250-PIPELINING\r\n250 AUTH PLAIN LOGIN\r\n"
        val source = FakeRawSource(raw).buffered()
        val (code, text) = readSmtpResponse(source)
        assertEquals(250, code)
        assertTrue(text.contains("250-PIPELINING"))
        assertTrue(text.endsWith("250 AUTH PLAIN LOGIN"))
    }

    @Test
    fun rejectHeaderInjectionInSubject() {
        assertFailsWith<IllegalArgumentException> {
            runBlocking {
                sendSmtpEmail(
                    SmtpConfig(host = "127.0.0.1", username = "a@b.com", password = "pw"),
                    EmailMessage(to = "c@d.com", subject = "hi\r\nBcc: evil@x.com", textBody = "x"),
                )
            }
        }
    }

    private class FakeRawSource(content: String) : AsyncRawSource {
        private val data = Buffer().apply { write(content.encodeToByteArray()) }

        override suspend fun readAtMostTo(sink: Buffer, byteCount: Long): Long =
            data.readAtMostTo(sink, byteCount)

        override suspend fun close() {}
    }
}
