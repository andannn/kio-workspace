package kio.draw.database

import kio.postgres.conn.PgConnectionPool
import kio.postgres.conn.exec
import kio.postgres.conn.param
import kio.postgres.conn.query
import kio.postgres.conn.useConnection
import kio.postgres.types.PgInt8
import kio.postgres.types.PgText
import kio.postgres.types.PgTimestampTz
import kio.postgres.types.PostgresInt8Serializer
import kio.postgres.types.PostgresTextSerializer
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.toList
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class DrawingEntity(
    @SerialName("id")
    val id: PgInt8,
    @SerialName("user_id")
    val userId: PgInt8,
    @SerialName("title")
    val title: PgText,
    @SerialName("canvas_data")
    val canvasData: PgText,
    @SerialName("create_at")
    val createAt: PgTimestampTz,
    @SerialName("update_at")
    val updateAt: PgTimestampTz,
)

@Serializable
data class DrawingMetaEntity(
    @SerialName("id")
    val id: PgInt8,
    @SerialName("title")
    val title: PgText,
    @SerialName("update_at")
    val updateAt: PgTimestampTz,
)

class DrawingRepository(private val pool: PgConnectionPool) {

    suspend fun listDrawings(userId: Long): List<DrawingMetaEntity> = pool.useConnection { conn ->
        conn.query<DrawingMetaEntity>(
            """
            select id, title, update_at
            from drawings
            where user_id = $1
            order by update_at desc, id desc
            """.trimIndent()
        ) {
            param(userId, PostgresInt8Serializer)
        }.toList()
    }

    suspend fun createDrawing(userId: Long, title: String = "Untitled"): DrawingEntity = pool.useConnection { conn ->
        conn.query<DrawingEntity>(
            """
            insert into drawings(user_id, title, canvas_data)
            values ($1, $2, '')
            returning *
            """.trimIndent()
        ) {
            param(userId, PostgresInt8Serializer)
            param(title, PostgresTextSerializer)
        }.firstOrNull() ?: error("Failed to create drawing")
    }

    suspend fun getDrawing(userId: Long, id: Long): DrawingEntity? = pool.useConnection { conn ->
        conn.query<DrawingEntity>(
            """
            select *
            from drawings
            where id = $1 and user_id = $2
            """.trimIndent()
        ) {
            param(id, PostgresInt8Serializer)
            param(userId, PostgresInt8Serializer)
        }.firstOrNull()
    }

    suspend fun saveDrawing(
        userId: Long,
        id: Long,
        title: String,
        canvasData: String,
    ): DrawingEntity? = pool.useConnection { conn ->
        conn.query<DrawingEntity>(
            """
            update drawings
            set title = $1,
                canvas_data = $2,
                update_at = now()
            where id = $3 and user_id = $4
            returning *
            """.trimIndent()
        ) {
            param(title, PostgresTextSerializer)
            param(canvasData, PostgresTextSerializer)
            param(id, PostgresInt8Serializer)
            param(userId, PostgresInt8Serializer)
        }.firstOrNull()
    }

    suspend fun deleteDrawing(userId: Long, id: Long) = pool.useConnection { conn ->
        conn.exec(
            """
            delete from drawings
            where id = $1 and user_id = $2
            """.trimIndent()
        ) {
            param(id, PostgresInt8Serializer)
            param(userId, PostgresInt8Serializer)
        }
    }
}
