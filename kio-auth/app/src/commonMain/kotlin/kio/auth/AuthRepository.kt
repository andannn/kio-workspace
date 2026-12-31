package kio.auth

import kio.auth.sdk.AuthUser
import kio.postgres.conn.PgConnectionPool
import kio.postgres.conn.useConnection

fun AuthRepository(pgPool: PgConnectionPool): AuthRepository = AuthRepositoryImpl(pgPool)

interface AuthRepository {
    suspend fun createUser(username: String, passwordHash: String, nickname: String = username): AuthUserRow?
    suspend fun findUserByUsername(username: String): AuthUserRow?
    suspend fun findUserByVerifiedEmail(email: String): AuthUserRow?
    suspend fun findUserById(userId: Long): AuthUserRow?
    suspend fun createSession(userId: Long, sessionId: String, ttlSeconds: Long)
    suspend fun findActiveUserBySessionId(sessionId: String): AuthUser?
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
    suspend fun getPasskeyCredentialById(credentialId: String): PasskeyCredentialEntity?
    suspend fun getPasskeyCredentialsByUserId(userId: Long): List<PasskeyCredentialEntity>
    suspend fun startPasskeyRegistration(userId: Long, challenge: String): List<PasskeyCredentialEntity>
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
    override suspend fun createUser(username: String, passwordHash: String, nickname: String): AuthUserRow? =
        pgPool.useConnection { it.createUser(username, passwordHash, nickname) }

    override suspend fun findUserByUsername(username: String): AuthUserRow? =
        pgPool.useConnection { it.findUserByUsername(username) }

    override suspend fun findUserByVerifiedEmail(email: String): AuthUserRow? =
        pgPool.useConnection { it.findUserByVerifiedEmail(email) }

    override suspend fun findUserById(userId: Long): AuthUserRow? =
        pgPool.useConnection { it.findUserById(userId) }

    override suspend fun createSession(userId: Long, sessionId: String, ttlSeconds: Long) {
        pgPool.useConnection { it.createSession(userId, sessionId, ttlSeconds) }
    }

    override suspend fun findActiveUserBySessionId(sessionId: String): AuthUser? =
        pgPool.useConnection { it.findActiveUserBySessionId(sessionId) }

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

    override suspend fun getPasskeyCredentialById(credentialId: String): PasskeyCredentialEntity? =
        pgPool.useConnection { it.getPasskeyCredentialById(credentialId) }

    override suspend fun getPasskeyCredentialsByUserId(userId: Long): List<PasskeyCredentialEntity> =
        pgPool.useConnection { it.getPasskeyCredentialsByUserId(userId) }

    override suspend fun startPasskeyRegistration(userId: Long, challenge: String): List<PasskeyCredentialEntity> =
        pgPool.useConnection {
            it.createPasskeyChallenge(challenge, userId = userId)
            it.getPasskeyCredentialsByUserId(userId)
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
