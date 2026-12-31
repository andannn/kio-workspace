package kio.auth.sdk

import kio.postgres.conn.PgConnectionPool
import kio.postgres.conn.param
import kio.postgres.conn.query
import kio.postgres.conn.useConnection
import kio.postgres.types.PgInt8
import kio.postgres.types.PgText
import kio.postgres.types.PostgresTextSerializer
import kio.shared.DbSchema
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

interface AuthClient {
    suspend fun getSessionUser(sessionId: String): AuthUser?
}

fun AuthClient(pgPool: PgConnectionPool): AuthClient = DbAuthClient(pgPool)

@Serializable
private data class ActiveSessionRow(
    @SerialName("user_id")
    val userId: PgInt8,
    @SerialName("username")
    val username: PgText,
    @SerialName("nickname")
    val nickname: PgText,
)

private class DbAuthClient(
    private val pgPool: PgConnectionPool,
) : AuthClient {

    override suspend fun getSessionUser(sessionId: String): AuthUser? {
        if (sessionId.isBlank()) return null

        val row = pgPool.useConnection { conn ->
            conn.query<ActiveSessionRow>(
                """
                SELECT user_id, username, nickname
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
            username = row.username,
            nickname = row.nickname,
        )
    }
}
