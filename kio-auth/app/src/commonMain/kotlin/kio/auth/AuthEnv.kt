package kio.auth

import kio.async.io.getEnv
import kio.shared.CURRENT_DATA_SOURCE
import kio.shared.DataSourceType
import kio.shared.DbEnv
import kio.shared.SmtpConfig
import kio.shared.loadDbEnv

data class AuthEnv(
    val db: DbEnv,
    val cookieDomain: String?,
    val tlsCert: String,
    val tlsKey: String,
    val smtp: SmtpConfig,
)

fun loadAuthEnv(dataSource: DataSourceType = CURRENT_DATA_SOURCE): AuthEnv = AuthEnv(
    db = loadDbEnv(defaultDatabase = "kio_auth"),
    cookieDomain = getEnv("AUTH_COOKIE_DOMAIN")?.takeIf { it.isNotBlank() },
    tlsCert = getEnv("TLS_CERT") ?: "",
    tlsKey = getEnv("TLS_KEY") ?: "",
    smtp = loadSmtpConfig(require = dataSource == DataSourceType.PRODUCTION),
)

private fun loadSmtpConfig(require: Boolean): SmtpConfig {
    val host = getEnv("SMTP_HOST")?.trim()?.takeIf { it.isNotEmpty() }
        ?: if (require) error("SMTP_HOST is required") else ""
    val username = getEnv("SMTP_USERNAME")?.trim()?.takeIf { it.isNotEmpty() }
        ?: if (require) error("SMTP_USERNAME is required") else ""
    val password = getEnv("SMTP_PASSWORD")?.takeIf { it.isNotEmpty() }
        ?: if (require) error("SMTP_PASSWORD is required") else ""
    return SmtpConfig(
        host = host,
        username = username,
        password = password,
        fromName = "Kio Auth",
    )
}
