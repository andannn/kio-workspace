import kio.note.common.imageUrlToLocalPath
import kio.shared.DbSchema
import kio.shared.loadDbEnv
import kio.shared.openPgConnection
import kio.shared.removeFile
import kio.postgres.conn.PgConnection
import kio.postgres.conn.param
import kio.postgres.conn.query
import kio.postgres.conn.transaction
import kio.postgres.types.PgInt8
import kio.postgres.types.PgText
import kio.postgres.types.PostgresInt4Serializer
import kio.postgres.types.PostgresInt8Serializer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.toList
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

private const val DEFAULT_BATCH_SIZE = 50L
private const val DEFAULT_RETENTION_DAYS = 1

@Serializable
private data class ExpiredTrashRow(
    @SerialName("note_id")
    val noteId: PgInt8,
    @SerialName("image_url")
    val imageUrl: PgText?,
)

suspend fun CoroutineScope.cleanupExpiredTrash(
    batchSize: Long = DEFAULT_BATCH_SIZE,
    retentionDays: Int = DEFAULT_RETENTION_DAYS,
): Boolean {
    val env = loadDbEnv()
    val conn = openPgConnection(env, schema = DbSchema.NOTE)

    var totalDeletedNotes = 0
    var totalDeletedFiles = 0

    return try {
        while (true) {
            val (deletedNotesCount, deletedFilesCount) = conn.deleteExpiredTrashBatch(batchSize, retentionDays)
            if (deletedNotesCount == 0) break

            totalDeletedNotes += deletedNotesCount
            totalDeletedFiles += deletedFilesCount
        }

        println("[TrashCleanup] Completed: deleted $totalDeletedNotes notes and $totalDeletedFiles attachments.")
        true
    } catch (t: Throwable) {
        println("[TrashCleanup] Failed: ${t.message}")
        false
    } finally {
        conn.close()
    }
}

private suspend fun PgConnection.deleteExpiredTrashBatch(
    batchSize: Long,
    retentionDays: Int,
): Pair<Int, Int> {
    return transaction { t ->
        val rows = t.query<ExpiredTrashRow>(
            """
            with expired as (
                select id
                from notes
                where delete_at is not null
                  and delete_at < now() - make_interval(days => $2)
                order by delete_at asc
                limit $1
                for update skip locked
            ),
            images as (
                select note_id, image_url
                from note_blocks
                where note_id in (select id from expired)
                  and image_url is not null
            ),
            deleted as (
                delete from notes
                where id in (select id from expired)
                returning id
            )
            select d.id as note_id, i.image_url as image_url
            from deleted d
            left join images i on i.note_id = d.id
            """.trimIndent()
        ) {
            param(batchSize, PostgresInt8Serializer)
            param(retentionDays, PostgresInt4Serializer)
        }.toList()

        if (rows.isEmpty()) {
            0 to 0
        } else {
            val deletedNoteCount = rows.map { it.noteId }.distinct().size
            val imageUrls = rows.mapNotNull { it.imageUrl }.distinct()

            var deletedFileCount = 0
            for (url in imageUrls) {
                val localPath = imageUrlToLocalPath(url)
                if (removeFile(localPath, mustExist = false)) {
                    deletedFileCount++
                }
            }

            deletedNoteCount to deletedFileCount
        }
    }
}
