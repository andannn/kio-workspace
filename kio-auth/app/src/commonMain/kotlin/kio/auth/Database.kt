package kio.auth

import kio.auth.sdk.AuthUser
import kio.postgres.conn.PgConnection
import kio.postgres.conn.exec
import kio.postgres.conn.param
import kio.postgres.conn.query
import kio.postgres.types.PgInt8
import kio.postgres.types.PgText
import kio.postgres.types.PgTimestampTz
import kio.postgres.types.PostgresInt8Serializer
import kio.postgres.types.PostgresTextSerializer
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.toList
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.nullable
import org.kotlincrypto.hash.sha2.SHA256

@Serializable
data class AuthUserRow(
    @SerialName("id")
    val id: PgInt8,
    @SerialName("username")
    val username: PgText,
    @SerialName("nickname")
    val nickname: PgText,
    @SerialName("password_hash")
    val passwordHash: PgText,
    @SerialName("status")
    val status: PgText,
)

@Serializable
data class PasskeyCredentialEntity(
    @SerialName("credential_id")
    val credentialId: PgText,
    @SerialName("user_id")
    val userId: PgInt8,
    @SerialName("public_key_x")
    val publicKeyX: PgText,
    @SerialName("public_key_y")
    val publicKeyY: PgText,
    @SerialName("sign_count")
    val signCount: PgInt8,
    @SerialName("label")
    val label: PgText,
    @SerialName("created_at")
    val createdAt: PgTimestampTz,
    @SerialName("last_used_at")
    val lastUsedAt: PgTimestampTz?,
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

suspend fun PgConnection.createUser(username: String, passwordHash: String, nickname: String = username): AuthUserRow? {
    return query<AuthUserRow>(
        """
        insert into users (username, password_hash, nickname)
        values ($1, $2, $3)
        on conflict (username) do nothing
        returning id, username, nickname, password_hash, status
        """.trimIndent()
    ) {
        param(username, PostgresTextSerializer)
        param(passwordHash, PostgresTextSerializer)
        param(nickname, PostgresTextSerializer)
    }.firstOrNull()
}

suspend fun PgConnection.findUserByUsername(username: String): AuthUserRow? {
    return query<AuthUserRow>(
        """
        select id, username, nickname, password_hash, status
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
        @SerialName("nickname")
        val nickname: PgText,
    )

    val row = query<SessionUserRow>(
        """
        select u.id, u.username, u.nickname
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

    return AuthUser(userId = row.id, username = row.username, nickname = row.nickname)
}

suspend fun PgConnection.deleteSession(sessionId: String) {
    exec("delete from sessions where id = $1") {
        param(sessionId, PostgresTextSerializer)
    }
}

suspend fun PgConnection.findUserById(userId: Long): AuthUserRow? {
    return query<AuthUserRow>(
        """
        select id, username, nickname, password_hash, status
        from users
        where id = $1
        limit 1
        """.trimIndent()
    ) {
        param(userId, PostgresInt8Serializer)
    }.firstOrNull()
}

suspend fun PgConnection.upsertPasskeyCredential(
    credentialId: String,
    userId: Long,
    publicKeyX: String,
    publicKeyY: String,
    signCount: Long,
    label: String = "",
) {
    exec(
        """
        insert into passkey_credentials (
            credential_id,
            user_id,
            public_key_x,
            public_key_y,
            sign_count,
            label
        )
        values ($1, $2, $3, $4, $5, $6)
        on conflict (credential_id) do update set
            user_id = excluded.user_id,
            public_key_x = excluded.public_key_x,
            public_key_y = excluded.public_key_y,
            sign_count = excluded.sign_count,
            label = excluded.label
        """.trimIndent()
    ) {
        param(credentialId, PostgresTextSerializer)
        param(userId, PostgresInt8Serializer)
        param(publicKeyX, PostgresTextSerializer)
        param(publicKeyY, PostgresTextSerializer)
        param(signCount, PostgresInt8Serializer)
        param(label, PostgresTextSerializer)
    }
}

suspend fun PgConnection.getPasskeyCredentialById(credentialId: String): PasskeyCredentialEntity? {
    return query<PasskeyCredentialEntity>(
        """
        select credential_id, user_id, public_key_x, public_key_y, sign_count, label, created_at, last_used_at
        from passkey_credentials
        where credential_id = $1
        limit 1
        """.trimIndent()
    ) {
        param(credentialId, PostgresTextSerializer)
    }.firstOrNull()
}

suspend fun PgConnection.getPasskeyCredentialsByUserId(userId: Long): List<PasskeyCredentialEntity> {
    return query<PasskeyCredentialEntity>(
        """
        select credential_id, user_id, public_key_x, public_key_y, sign_count, label, created_at, last_used_at
        from passkey_credentials
        where user_id = $1
        order by created_at desc
        """.trimIndent()
    ) {
        param(userId, PostgresInt8Serializer)
    }.toList()
}

suspend fun PgConnection.touchPasskeyCredentialUsage(credentialId: String, signCount: Long) {
    exec(
        """
        update passkey_credentials
        set sign_count = $2,
            last_used_at = now()
        where credential_id = $1
        """.trimIndent()
    ) {
        param(credentialId, PostgresTextSerializer)
        param(signCount, PostgresInt8Serializer)
    }
}

suspend fun PgConnection.deletePasskeyCredential(credentialId: String, userId: Long): Boolean {
    @Serializable
    class DeletedRow(@SerialName("credential_id") val credentialId: PgText)

    val row = query<DeletedRow>(
        """
        delete from passkey_credentials
        where credential_id = $1 and user_id = $2
        returning credential_id
        """.trimIndent()
    ) {
        param(credentialId, PostgresTextSerializer)
        param(userId, PostgresInt8Serializer)
    }.firstOrNull()
    return row != null
}

suspend fun PgConnection.createPasskeyChallenge(challenge: String, userId: Long?) {
    exec("delete from passkey_challenges where expires_at <= now()")
    exec(
        """
        insert into passkey_challenges (challenge, user_id)
        values ($1, $2)
        """.trimIndent()
    ) {
        param(challenge, PostgresTextSerializer)
        param(userId, PostgresInt8Serializer.nullable)
    }
}

suspend fun PgConnection.consumePasskeyChallenge(challenge: String, expectedUserId: Long? = null): Boolean {
    @Serializable
    class ConsumedChallenge(val challenge: PgText)

    val row = if (expectedUserId != null) {
        query<ConsumedChallenge>(
            """
            delete from passkey_challenges
            where challenge = $1 and user_id = $2 and expires_at > now()
            returning challenge
            """.trimIndent()
        ) {
            param(challenge, PostgresTextSerializer)
            param(expectedUserId, PostgresInt8Serializer)
        }.firstOrNull()
    } else {
        query<ConsumedChallenge>(
            """
            delete from passkey_challenges
            where challenge = $1 and user_id is null and expires_at > now()
            returning challenge
            """.trimIndent()
        ) {
            param(challenge, PostgresTextSerializer)
        }.firstOrNull()
    }
    return row != null
}
