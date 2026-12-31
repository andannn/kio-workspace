package kio.auth.internal

import kio.auth.MAX_EMAIL_VERIFICATION_ATTEMPTS
import kio.postgres.conn.PgConnection
import kio.postgres.conn.exec
import kio.postgres.conn.param
import kio.postgres.conn.query
import kio.postgres.conn.transaction
import kio.postgres.types.PgBool
import kio.postgres.types.PgInt4
import kio.postgres.types.PgInt8
import kio.postgres.types.PostgresInt4Serializer
import kio.postgres.types.PgText
import kio.postgres.types.PgTimestampTz
import kio.postgres.types.PostgresInt8Serializer
import kio.postgres.types.PostgresTextSerializer
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.toList
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.nullable

@Serializable
internal data class AuthUserRow(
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
    @SerialName("email")
    val email: PgText? = null,
    @SerialName("email_verified")
    val emailVerified: PgBool = false,
    @SerialName("avatar_key")
    val avatarKey: PgText? = null,
)

@Serializable
internal data class PasskeyCredentialEntity(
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

internal suspend fun PgConnection.createUser(username: String, passwordHash: String, nickname: String = username): AuthUserRow? {
    return query<AuthUserRow>(
        """
        INSERT INTO users (username, password_hash, nickname)
        VALUES ($1, $2, $3)
        ON CONFLICT (username) DO NOTHING
        RETURNING id, username, nickname, password_hash, status, email, email_verified, avatar_key
        """.trimIndent()
    ) {
        param(username, PostgresTextSerializer)
        param(passwordHash, PostgresTextSerializer)
        param(nickname, PostgresTextSerializer)
    }.firstOrNull()
}

internal suspend fun PgConnection.findUserByUsername(username: String): AuthUserRow? {
    return query<AuthUserRow>(
        """
        SELECT id, username, nickname, password_hash, status, email, email_verified, avatar_key
        FROM users
        WHERE username = $1
        LIMIT 1
        """.trimIndent()
    ) {
        param(username, PostgresTextSerializer)
    }.firstOrNull()
}

internal suspend fun PgConnection.findUserByVerifiedEmail(email: String): AuthUserRow? {
    return query<AuthUserRow>(
        """
        SELECT id, username, nickname, password_hash, status, email, email_verified, avatar_key
        FROM users
        WHERE LOWER(email) = LOWER($1)
          AND email_verified = TRUE
        LIMIT 1
        """.trimIndent()
    ) {
        param(email, PostgresTextSerializer)
    }.firstOrNull()
}

suspend fun PgConnection.createSession(userId: Long, sessionId: String, ttlSeconds: Long) {
    val ret = exec(
        """
        INSERT INTO sessions (id, user_id, expires_at)
        VALUES ($1, $2, NOW() + ($3 || ' seconds')::INTERVAL)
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

internal suspend fun PgConnection.findActiveUserIdBySessionId(sessionId: String): Long? {
    @Serializable
    data class SessionUserRow(
        @SerialName("id")
        val id: PgInt8,
    )

    return query<SessionUserRow>(
        """
        SELECT u.id
        FROM sessions s
        JOIN users u ON u.id = s.user_id
        WHERE s.id = $1
          AND s.expires_at > NOW()
          AND u.status = 'ACTIVE'
        LIMIT 1
        """.trimIndent()
    ) {
        param(sessionId, PostgresTextSerializer)
    }.firstOrNull()?.id
}

suspend fun PgConnection.deleteSession(sessionId: String) {
    exec("DELETE FROM sessions WHERE id = $1") {
        param(sessionId, PostgresTextSerializer)
    }
}

internal suspend fun PgConnection.findUserById(userId: Long): AuthUserRow? {
    return query<AuthUserRow>(
        """
        SELECT id, username, nickname, password_hash, status, email, email_verified, avatar_key
        FROM users
        WHERE id = $1
        LIMIT 1
        """.trimIndent()
    ) {
        param(userId, PostgresInt8Serializer)
    }.firstOrNull()
}

suspend fun PgConnection.isEmailBoundByOtherUser(email: String, excludeUserId: Long): Boolean {
    @Serializable
    class ExistsRow(@SerialName("id") val id: PgInt8)

    val row = query<ExistsRow>(
        """
        SELECT id
        FROM users
        WHERE LOWER(email) = LOWER($1)
          AND id <> $2
        LIMIT 1
        """.trimIndent()
    ) {
        param(email, PostgresTextSerializer)
        param(excludeUserId, PostgresInt8Serializer)
    }.firstOrNull()
    return row != null
}

suspend fun PgConnection.hasRecentEmailVerification(
    userId: Long,
    cooldownSeconds: Long,
    purpose: String? = null,
): Boolean {
    @Serializable
    class RecentRow(@SerialName("id") val id: PgInt8)

    val row = if (purpose == null) {
        query<RecentRow>(
            """
            SELECT id
            FROM email_verifications
            WHERE user_id = $1
              AND created_at > NOW() - ($2 || ' seconds')::INTERVAL
            LIMIT 1
            """.trimIndent()
        ) {
            param(userId, PostgresInt8Serializer)
            param(cooldownSeconds.toString(), PostgresTextSerializer)
        }.firstOrNull()
    } else {
        query<RecentRow>(
            """
            SELECT id
            FROM email_verifications
            WHERE user_id = $1
              AND purpose = $2
              AND created_at > NOW() - ($3 || ' seconds')::INTERVAL
            LIMIT 1
            """.trimIndent()
        ) {
            param(userId, PostgresInt8Serializer)
            param(purpose, PostgresTextSerializer)
            param(cooldownSeconds.toString(), PostgresTextSerializer)
        }.firstOrNull()
    }
    return row != null
}

suspend fun PgConnection.createEmailVerification(
    userId: Long,
    email: String,
    code: String,
    purpose: String = "BIND",
) {
    exec("DELETE FROM email_verifications WHERE expires_at <= NOW() OR (user_id = $1 AND purpose = $2)") {
        param(userId, PostgresInt8Serializer)
        param(purpose, PostgresTextSerializer)
    }
    exec(
        """
        INSERT INTO email_verifications (user_id, email, code, purpose)
        VALUES ($1, $2, $3, $4)
        """.trimIndent()
    ) {
        param(userId, PostgresInt8Serializer)
        param(email, PostgresTextSerializer)
        param(code, PostgresTextSerializer)
        param(purpose, PostgresTextSerializer)
    }
}

suspend fun PgConnection.verifyAndBindEmail(userId: Long, email: String, code: String): Boolean {
    @Serializable
    class VerifiedRow(@SerialName("id") val id: PgInt8)

    val consumed = query<VerifiedRow>(
        """
        DELETE FROM email_verifications
        WHERE user_id = $1
          AND LOWER(email) = LOWER($2)
          AND code = $3
          AND purpose = 'BIND'
          AND expires_at > NOW()
        RETURNING id
        """.trimIndent()
    ) {
        param(userId, PostgresInt8Serializer)
        param(email, PostgresTextSerializer)
        param(code, PostgresTextSerializer)
    }.firstOrNull() ?: return false

    exec(
        """
        UPDATE users
        SET email = $2,
            email_verified = TRUE,
            updated_at = NOW()
        WHERE id = $1
        """.trimIndent()
    ) {
        param(userId, PostgresInt8Serializer)
        param(email, PostgresTextSerializer)
    }
    return true
}

suspend fun PgConnection.verifyEmailLoginCode(userId: Long, email: String, code: String): Boolean {
    @Serializable
    class VerifiedRow(@SerialName("id") val id: PgInt8)

    val consumed = query<VerifiedRow>(
        """
        DELETE FROM email_verifications
        WHERE user_id = $1
          AND LOWER(email) = LOWER($2)
          AND code = $3
          AND purpose = 'LOGIN'
          AND expires_at > NOW()
        RETURNING id
        """.trimIndent()
    ) {
        param(userId, PostgresInt8Serializer)
        param(email, PostgresTextSerializer)
        param(code, PostgresTextSerializer)
    }.firstOrNull()
    return consumed != null
}

enum class ResetPasswordResult {
    Success,
    ExpiredOrMissing,
    InvalidCode,
    TooManyAttempts,
}

suspend fun PgConnection.resetPasswordWithEmailCode(
    userId: Long,
    email: String,
    code: String,
    newPasswordHash: String,
): ResetPasswordResult {
    @Serializable
    class VerificationRow(
        @SerialName("id") val id: PgInt8,
        @SerialName("code") val code: PgText,
        @SerialName("attempts") val attempts: PgInt4,
    )

    return transaction { tx ->
        val row = tx.query<VerificationRow>(
            """
            SELECT id, code, attempts
            FROM email_verifications
            WHERE user_id = $1
              AND LOWER(email) = LOWER($2)
              AND purpose = 'PASSWORD_RESET'
              AND expires_at > NOW()
            ORDER BY id DESC
            LIMIT 1
            FOR UPDATE
            """.trimIndent()
        ) {
            param(userId, PostgresInt8Serializer)
            param(email, PostgresTextSerializer)
        }.firstOrNull() ?: return@transaction ResetPasswordResult.ExpiredOrMissing

        if (row.code != code) {
            val nextAttempts = row.attempts + 1
            if (nextAttempts >= MAX_EMAIL_VERIFICATION_ATTEMPTS) {
                tx.exec("DELETE FROM email_verifications WHERE id = $1") {
                    param(row.id, PostgresInt8Serializer)
                }
                return@transaction ResetPasswordResult.TooManyAttempts
            }
            tx.exec("UPDATE email_verifications SET attempts = $2 WHERE id = $1") {
                param(row.id, PostgresInt8Serializer)
                param(nextAttempts, PostgresInt4Serializer)
            }
            return@transaction ResetPasswordResult.InvalidCode
        }

        tx.exec("DELETE FROM email_verifications WHERE id = $1") {
            param(row.id, PostgresInt8Serializer)
        }
        tx.exec(
            """
            UPDATE users
            SET password_hash = $2,
                updated_at = NOW()
            WHERE id = $1
            """.trimIndent()
        ) {
            param(userId, PostgresInt8Serializer)
            param(newPasswordHash, PostgresTextSerializer)
        }
        tx.exec("DELETE FROM sessions WHERE user_id = $1") {
            param(userId, PostgresInt8Serializer)
        }
        ResetPasswordResult.Success
    }
}

suspend fun PgConnection.updateNickname(userId: Long, nickname: String) {
    exec(
        """
        UPDATE users
        SET nickname = $2,
            updated_at = NOW()
        WHERE id = $1
        """.trimIndent()
    ) {
        param(userId, PostgresInt8Serializer)
        param(nickname, PostgresTextSerializer)
    }
}

internal suspend fun PgConnection.updateAvatarKey(userId: Long, avatarKey: String?): String? {
    @Serializable
    class OldAvatarRow(@SerialName("avatar_key") val avatarKey: PgText? = null)

    return query<OldAvatarRow>(
        """
        UPDATE users u
        SET avatar_key = $2,
            updated_at = NOW()
        FROM (SELECT avatar_key FROM users WHERE id = $1) old
        WHERE u.id = $1
        RETURNING old.avatar_key
        """.trimIndent()
    ) {
        param(userId, PostgresInt8Serializer)
        param(avatarKey, PostgresTextSerializer.nullable)
    }.firstOrNull()?.avatarKey
}

suspend fun PgConnection.updatePassword(
    userId: Long,
    newPasswordHash: String,
    keepSessionId: String? = null,
) {
    transaction { tx ->
        tx.exec(
            """
            UPDATE users
            SET password_hash = $2,
                updated_at = NOW()
            WHERE id = $1
            """.trimIndent()
        ) {
            param(userId, PostgresInt8Serializer)
            param(newPasswordHash, PostgresTextSerializer)
        }
        if (keepSessionId != null) {
            tx.exec("DELETE FROM sessions WHERE user_id = $1 AND id <> $2") {
                param(userId, PostgresInt8Serializer)
                param(keepSessionId, PostgresTextSerializer)
            }
        } else {
            tx.exec("DELETE FROM sessions WHERE user_id = $1") {
                param(userId, PostgresInt8Serializer)
            }
        }
    }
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
        INSERT INTO passkey_credentials (
            credential_id,
            user_id,
            public_key_x,
            public_key_y,
            sign_count,
            label
        )
        VALUES ($1, $2, $3, $4, $5, $6)
        ON CONFLICT (credential_id) DO UPDATE SET
            user_id = EXCLUDED.user_id,
            public_key_x = EXCLUDED.public_key_x,
            public_key_y = EXCLUDED.public_key_y,
            sign_count = EXCLUDED.sign_count,
            label = EXCLUDED.label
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

internal suspend fun PgConnection.getPasskeyCredentialById(credentialId: String): PasskeyCredentialEntity? {
    return query<PasskeyCredentialEntity>(
        """
        SELECT credential_id, user_id, public_key_x, public_key_y, sign_count, label, created_at, last_used_at
        FROM passkey_credentials
        WHERE credential_id = $1
        LIMIT 1
        """.trimIndent()
    ) {
        param(credentialId, PostgresTextSerializer)
    }.firstOrNull()
}

internal suspend fun PgConnection.getPasskeyCredentialsByUserId(userId: Long): List<PasskeyCredentialEntity> {
    return query<PasskeyCredentialEntity>(
        """
        SELECT credential_id, user_id, public_key_x, public_key_y, sign_count, label, created_at, last_used_at
        FROM passkey_credentials
        WHERE user_id = $1
        ORDER BY created_at DESC
        """.trimIndent()
    ) {
        param(userId, PostgresInt8Serializer)
    }.toList()
}

suspend fun PgConnection.touchPasskeyCredentialUsage(credentialId: String, signCount: Long) {
    exec(
        """
        UPDATE passkey_credentials
        SET sign_count = $2,
            last_used_at = NOW()
        WHERE credential_id = $1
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
        DELETE FROM passkey_credentials
        WHERE credential_id = $1 AND user_id = $2
        RETURNING credential_id
        """.trimIndent()
    ) {
        param(credentialId, PostgresTextSerializer)
        param(userId, PostgresInt8Serializer)
    }.firstOrNull()
    return row != null
}

suspend fun PgConnection.createPasskeyChallenge(challenge: String, userId: Long?) {
    exec("DELETE FROM passkey_challenges WHERE expires_at <= NOW()")
    exec(
        """
        INSERT INTO passkey_challenges (challenge, user_id)
        VALUES ($1, $2)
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
            DELETE FROM passkey_challenges
            WHERE challenge = $1 AND user_id = $2 AND expires_at > NOW()
            RETURNING challenge
            """.trimIndent()
        ) {
            param(challenge, PostgresTextSerializer)
            param(expectedUserId, PostgresInt8Serializer)
        }.firstOrNull()
    } else {
        query<ConsumedChallenge>(
            """
            DELETE FROM passkey_challenges
            WHERE challenge = $1 AND user_id IS NULL AND expires_at > NOW()
            RETURNING challenge
            """.trimIndent()
        ) {
            param(challenge, PostgresTextSerializer)
        }.firstOrNull()
    }
    return row != null
}
