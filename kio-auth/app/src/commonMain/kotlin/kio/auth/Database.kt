package kio.auth

import kio.auth.sdk.AuthUser
import kio.postgres.conn.PgConnection
import kio.postgres.conn.exec
import kio.postgres.conn.param
import kio.postgres.conn.query
import kio.postgres.types.PgInt8
import kio.postgres.types.PgText
import kio.postgres.types.PostgresInt8Serializer
import kio.postgres.types.PostgresTextSerializer
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import org.kotlincrypto.hash.sha2.SHA256

@Serializable
data class AuthUserRow(
    @SerialName("id")
    val id: PgInt8,
    @SerialName("username")
    val username: PgText,
    @SerialName("password_hash")
    val passwordHash: PgText,
    @SerialName("status")
    val status: PgText,
)

fun hashPassword(password: String): String {
    val digest = SHA256().digest(password.encodeToByteArray())
    return digest.joinToString("") { byte ->
        val v = byte.toInt() and 0xFF
        val hi = "0123456789abcdef"[v ushr 4]
        val lo = "0123456789abcdef"[v and 0x0F]
        "$hi$lo"
    }
}

suspend fun PgConnection.createUser(username: String, passwordHash: String): AuthUserRow? {
    return query<AuthUserRow>(
        """
        insert into users (username, password_hash)
        values ($1, $2)
        on conflict (username) do nothing
        returning id, username, password_hash, status
        """.trimIndent()
    ) {
        param(username, PostgresTextSerializer)
        param(passwordHash, PostgresTextSerializer)
    }.firstOrNull()
}

suspend fun PgConnection.findUserByUsername(username: String): AuthUserRow? {
    return query<AuthUserRow>(
        """
        select id, username, password_hash, status
        from users
        where username = $1
        limit 1
        """.trimIndent()
    ) {
        param(username, PostgresTextSerializer)
    }.firstOrNull()
}

suspend fun PgConnection.createSession(userId: Long, sessionId: String, ttlSeconds: Long) {
    val ret = exec(
        """
        insert into sessions (id, user_id, expires_at)
        values ($1, $2, now() + ($3 || ' seconds')::interval)
        """.trimIndent()
    ) {
        param(sessionId, PostgresTextSerializer)
        param(userId, PostgresInt8Serializer)
        param(ttlSeconds.toString(), PostgresTextSerializer)
    }

    if (ret != "INSERT 0 1") {
        error("create session failed: $ret")
    }
}

suspend fun PgConnection.findActiveUserBySessionId(sessionId: String): AuthUser? {
    @Serializable
    data class SessionUserRow(
        @SerialName("id")
        val id: PgInt8,
        @SerialName("username")
        val username: PgText,
    )

    val row = query<SessionUserRow>(
        """
        select u.id, u.username
        from sessions s
        join users u on u.id = s.user_id
        where s.id = $1
          and s.expires_at > now()
          and u.status = 'ACTIVE'
        limit 1
        """.trimIndent()
    ) {
        param(sessionId, PostgresTextSerializer)
    }.firstOrNull() ?: return null

    return AuthUser(userId = row.id, username = row.username)
}

suspend fun PgConnection.deleteSession(sessionId: String) {
    exec("delete from sessions where id = $1") {
        param(sessionId, PostgresTextSerializer)
    }
}
