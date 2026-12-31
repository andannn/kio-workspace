package kio.auth

import kio.auth.internal.AuthUserRow
import kio.auth.internal.PasskeyCredentialEntity
import kio.auth.internal.ResetPasswordResult
import kio.auth.internal.consumePasskeyChallenge
import kio.auth.internal.createEmailVerification
import kio.auth.internal.createPasskeyChallenge
import kio.auth.internal.createSession
import kio.auth.internal.createUser
import kio.auth.internal.deletePasskeyCredential
import kio.auth.internal.deleteSession
import kio.auth.internal.findActiveUserIdBySessionId
import kio.auth.internal.findUserById
import kio.auth.internal.findUserByUsername
import kio.auth.internal.findUserByVerifiedEmail
import kio.auth.internal.getPasskeyCredentialById
import kio.auth.internal.getPasskeyCredentialsByUserId
import kio.auth.internal.hasRecentEmailVerification
import kio.auth.internal.isEmailBoundByOtherUser
import kio.auth.internal.resetPasswordWithEmailCode
import kio.auth.internal.touchPasskeyCredentialUsage
import kio.auth.internal.updateNickname
import kio.auth.internal.updatePassword
import kio.auth.internal.upsertPasskeyCredential
import kio.auth.internal.verifyAndBindEmail
import kio.auth.internal.verifyEmailLoginCode
import kio.postgres.conn.PgConnectionPool
import kio.postgres.conn.useConnection

fun AuthRepository(pgPool: PgConnectionPool): AuthRepository = AuthRepositoryImpl(pgPool)

data class AuthAccount(
    val id: Long,
    val username: String,
    val nickname: String,
    val passwordHash: String,
    val status: String,
    val email: String? = null,
    val emailVerified: Boolean = false,
)

data class PasskeyCredential(
    val credentialId: String,
    val userId: Long,
    val publicKeyX: String,
    val publicKeyY: String,
    val signCount: Long,
    val label: String,
    val createdAt: String,
    val lastUsedAt: String?,
)

interface AuthRepository {
    suspend fun createUser(username: String, passwordHash: String, nickname: String = username): AuthAccount?
    suspend fun findUserByUsername(username: String): AuthAccount?
    suspend fun findUserByVerifiedEmail(email: String): AuthAccount?
    suspend fun findUserById(userId: Long): AuthAccount?
    suspend fun createSession(userId: Long, sessionId: String, ttlSeconds: Long)
    suspend fun findActiveUserIdBySessionId(sessionId: String): Long?
    suspend fun deleteSession(sessionId: String)

    suspend fun isEmailBoundByOtherUser(email: String, excludeUserId: Long): Boolean
    suspend fun hasRecentEmailVerification(
        userId: Long,
        cooldownSeconds: Long,
        purpose: String? = null,
    ): Boolean
    suspend fun createEmailVerification(userId: Long, email: String, code: String, purpose: String = "BIND")
    suspend fun verifyAndBindEmail(userId: Long, email: String, code: String): Boolean
    suspend fun verifyEmailLoginCode(userId: Long, email: String, code: String): Boolean
    suspend fun resetPasswordWithEmailCode(
        userId: Long,
        email: String,
        code: String,
        newPasswordHash: String,
    ): ResetPasswordResult
    suspend fun updateNickname(userId: Long, nickname: String)
    suspend fun updatePassword(
        userId: Long,
        newPasswordHash: String,
        keepSessionId: String? = null,
    )

    suspend fun createPasskeyChallenge(challenge: String, userId: Long?)
    suspend fun consumePasskeyChallenge(challenge: String, expectedUserId: Long? = null): Boolean
    suspend fun getPasskeyCredentialById(credentialId: String): PasskeyCredential?
    suspend fun getPasskeyCredentialsByUserId(userId: Long): List<PasskeyCredential>
    suspend fun startPasskeyRegistration(userId: Long, challenge: String): List<PasskeyCredential>
    suspend fun upsertPasskeyCredential(
        credentialId: String,
        userId: Long,
        publicKeyX: String,
        publicKeyY: String,
        signCount: Long,
        label: String = "",
    )
    suspend fun completePasskeyLogin(
        credentialId: String,
        signCount: Long,
        userId: Long,
        sessionId: String,
        ttlSeconds: Long,
    )
    suspend fun deletePasskeyCredential(credentialId: String, userId: Long): Boolean
}

private class AuthRepositoryImpl(
    private val pgPool: PgConnectionPool,
) : AuthRepository {
    override suspend fun createUser(username: String, passwordHash: String, nickname: String): AuthAccount? =
        pgPool.useConnection { it.createUser(username, passwordHash, nickname)?.toDomain() }

    override suspend fun findUserByUsername(username: String): AuthAccount? =
        pgPool.useConnection { it.findUserByUsername(username)?.toDomain() }

    override suspend fun findUserByVerifiedEmail(email: String): AuthAccount? =
        pgPool.useConnection { it.findUserByVerifiedEmail(email)?.toDomain() }

    override suspend fun findUserById(userId: Long): AuthAccount? =
        pgPool.useConnection { it.findUserById(userId)?.toDomain() }

    override suspend fun createSession(userId: Long, sessionId: String, ttlSeconds: Long) {
        pgPool.useConnection { it.createSession(userId, sessionId, ttlSeconds) }
    }

    override suspend fun findActiveUserIdBySessionId(sessionId: String): Long? =
        pgPool.useConnection { it.findActiveUserIdBySessionId(sessionId) }

    override suspend fun deleteSession(sessionId: String) {
        pgPool.useConnection { it.deleteSession(sessionId) }
    }

    override suspend fun isEmailBoundByOtherUser(email: String, excludeUserId: Long): Boolean =
        pgPool.useConnection { it.isEmailBoundByOtherUser(email, excludeUserId) }

    override suspend fun hasRecentEmailVerification(userId: Long, cooldownSeconds: Long, purpose: String?): Boolean =
        pgPool.useConnection { it.hasRecentEmailVerification(userId, cooldownSeconds, purpose) }

    override suspend fun createEmailVerification(userId: Long, email: String, code: String, purpose: String) {
        pgPool.useConnection { it.createEmailVerification(userId, email, code, purpose) }
    }

    override suspend fun verifyAndBindEmail(userId: Long, email: String, code: String): Boolean =
        pgPool.useConnection { it.verifyAndBindEmail(userId, email, code) }

    override suspend fun verifyEmailLoginCode(userId: Long, email: String, code: String): Boolean =
        pgPool.useConnection { it.verifyEmailLoginCode(userId, email, code) }

    override suspend fun resetPasswordWithEmailCode(
        userId: Long,
        email: String,
        code: String,
        newPasswordHash: String,
    ): ResetPasswordResult =
        pgPool.useConnection { it.resetPasswordWithEmailCode(userId, email, code, newPasswordHash) }

    override suspend fun updateNickname(userId: Long, nickname: String) {
        pgPool.useConnection { it.updateNickname(userId, nickname) }
    }

    override suspend fun updatePassword(
        userId: Long,
        newPasswordHash: String,
        keepSessionId: String?,
    ) {
        pgPool.useConnection { it.updatePassword(userId, newPasswordHash, keepSessionId) }
    }

    override suspend fun createPasskeyChallenge(challenge: String, userId: Long?) {
        pgPool.useConnection { it.createPasskeyChallenge(challenge, userId) }
    }

    override suspend fun consumePasskeyChallenge(challenge: String, expectedUserId: Long?): Boolean =
        pgPool.useConnection { it.consumePasskeyChallenge(challenge, expectedUserId) }

    override suspend fun getPasskeyCredentialById(credentialId: String): PasskeyCredential? =
        pgPool.useConnection { it.getPasskeyCredentialById(credentialId)?.toDomain() }

    override suspend fun getPasskeyCredentialsByUserId(userId: Long): List<PasskeyCredential> =
        pgPool.useConnection { it.getPasskeyCredentialsByUserId(userId).map { entity -> entity.toDomain() } }

    override suspend fun startPasskeyRegistration(userId: Long, challenge: String): List<PasskeyCredential> =
        pgPool.useConnection {
            it.createPasskeyChallenge(challenge, userId = userId)
            it.getPasskeyCredentialsByUserId(userId).map { entity -> entity.toDomain() }
        }

    override suspend fun upsertPasskeyCredential(
        credentialId: String,
        userId: Long,
        publicKeyX: String,
        publicKeyY: String,
        signCount: Long,
        label: String,
    ) {
        pgPool.useConnection {
            it.upsertPasskeyCredential(
                credentialId = credentialId,
                userId = userId,
                publicKeyX = publicKeyX,
                publicKeyY = publicKeyY,
                signCount = signCount,
                label = label,
            )
        }
    }

    override suspend fun completePasskeyLogin(
        credentialId: String,
        signCount: Long,
        userId: Long,
        sessionId: String,
        ttlSeconds: Long,
    ) {
        pgPool.useConnection {
            it.touchPasskeyCredentialUsage(credentialId, signCount)
            it.createSession(userId, sessionId, ttlSeconds)
        }
    }

    override suspend fun deletePasskeyCredential(credentialId: String, userId: Long): Boolean =
        pgPool.useConnection { it.deletePasskeyCredential(credentialId, userId) }
}

private fun AuthUserRow.toDomain() = AuthAccount(
    id = id,
    username = username,
    nickname = nickname,
    passwordHash = passwordHash,
    status = status,
    email = email,
    emailVerified = emailVerified,
)

private fun PasskeyCredentialEntity.toDomain() = PasskeyCredential(
    credentialId = credentialId,
    userId = userId,
    publicKeyX = publicKeyX,
    publicKeyY = publicKeyY,
    signCount = signCount,
    label = label,
    createdAt = createdAt.toString(),
    lastUsedAt = lastUsedAt?.toString(),
)
