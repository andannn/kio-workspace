package kio.auth

import kio.async.io.getEnv
import kio.shared.DbEnv
import kio.shared.loadDbEnv

data class AuthEnv(
    val db: DbEnv,
    val cookieDomain: String?,
    val tlsCert: String,
    val tlsKey: String,
)

fun loadAuthEnv(): AuthEnv = AuthEnv(
    db = loadDbEnv(defaultDatabase = "kio_auth"),
    cookieDomain = getEnv("AUTH_COOKIE_DOMAIN")?.takeIf { it.isNotBlank() },
    tlsCert = getEnv("TLS_CERT") ?: "",
    tlsKey = getEnv("TLS_KEY") ?: "",
)
