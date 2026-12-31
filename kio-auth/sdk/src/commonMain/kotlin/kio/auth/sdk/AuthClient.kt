package kio.auth.sdk

import kio.postgres.conn.PgConnectionPool
import kio.postgres.conn.param
import kio.postgres.conn.query
import kio.postgres.conn.useConnection
import kio.postgres.types.PgInt8
import kio.postgres.types.PgText
import kio.postgres.types.PostgresInt8Serializer
import kio.postgres.types.PostgresTextSerializer
import kio.shared.DbSchema
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

interface AuthClient {
    suspend fun getSessionUser(sessionId: String): AuthUser?
    suspend fun getUserProfile(userId: Long): UserProfile?
}

fun AuthClient(pgPool: PgConnectionPool): AuthClient = DbAuthClient(pgPool)

@Serializable
private data class ActiveSessionRow(
    @SerialName("user_id")
    val userId: PgInt8,
)

@Serializable
private data class UserProfileRow(
    @SerialName("id")
    val id: PgInt8,
    @SerialName("username")
    val username: PgText,
    @SerialName("nickname")
    val nickname: PgText,
    @SerialName("avatar_key")
    val avatarKey: PgText? = null,
)

private class DbAuthClient(
    private val pgPool: PgConnectionPool,
) : AuthClient {

    override suspend fun getSessionUser(sessionId: String): AuthUser? {
        if (sessionId.isBlank()) return null

        val row = pgPool.useConnection { conn ->
            conn.query<ActiveSessionRow>(
                """
                SELECT user_id
                FROM ${DbSchema.AUTH.schemaName}.active_sessions
                WHERE session_id = $1
                LIMIT 1
                """.trimIndent()
            ) {
                param(sessionId, PostgresTextSerializer)
            }.firstOrNull()
        } ?: return null

        return AuthUser(
            userId = row.userId,
        )
    }

    override suspend fun getUserProfile(userId: Long): UserProfile? {
        val row = pgPool.useConnection { conn ->
            conn.query<UserProfileRow>(
                """
                SELECT id, username, nickname, avatar_key
                FROM ${DbSchema.AUTH.schemaName}.user_profiles
                WHERE id = $1
                LIMIT 1
                """.trimIndent()
            ) {
                param(userId, PostgresInt8Serializer)
            }.firstOrNull()
        } ?: return null

        return UserProfile(
            userId = row.id,
            username = row.username,
            nickname = row.nickname,
            avatarKey = row.avatarKey,
        )
    }
}
