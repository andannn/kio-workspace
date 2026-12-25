import kio.async.poller.select.Select
import kio.async.runPollEventLoop
import kio.note.db.dropAllTables
import kio.note.db.migrations
import kio.note.shared.UPLOAD_DIR
import kio.note.shared.loadDbEnv
import kio.note.shared.openPgConnection
import kio.postgres.conn.PgConnection
import kio.postgres.conn.exec
import kio.postgres.conn.query
import kio.postgres.migration.MigrationResult
import kio.postgres.migration.migrate
import kio.postgres.types.PgInt8
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.withTimeout
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

class TrashCleanupTest {

    @Serializable
    private data class NoteIdRow(
        @SerialName("id")
        val id: PgInt8,
    )

    @Test
    fun cleanupDeletesOnlyExpiredNotesAndExistingAttachments() = withTestPgDatabase {
        assertIs<MigrationResult.Success>(migrate(migrations))

        val uploadDir = Path(UPLOAD_DIR)
        SystemFileSystem.createDirectories(uploadDir)

        val activeFile = Path(UPLOAD_DIR, "test_cleanup_active.webp")
        val recentFile = Path(UPLOAD_DIR, "test_cleanup_recent.webp")
        val expiredFile = Path(UPLOAD_DIR, "test_cleanup_expired.webp")

        try {
            createDummyFile(activeFile)
            createDummyFile(recentFile)
            createDummyFile(expiredFile)

            exec(
                """
                with u as (
                    select id from users where username = 'preset' limit 1
                ),
                n_active as (
                    insert into notes(title, user_id, delete_at)
                    select 'active note', id, null from u
                    returning id
                ),
                n_recent as (
                    insert into notes(title, user_id, delete_at)
                    select 'recent trash', id, now() - interval '12 hours' from u
                    returning id
                ),
                n_expired as (
                    insert into notes(title, user_id, delete_at)
                    select 'expired trash', id, now() - interval '2 days' from u
                    returning id
                ),
                n_expired_missing as (
                    insert into notes(title, user_id, delete_at)
                    select 'expired missing file', id, now() - interval '3 days' from u
                    returning id
                )
                insert into note_blocks(note_id, type, sort_order, image_url)
                select id, 'image', 1, '/attachments/test_cleanup_active.webp' from n_active
                union all
                select id, 'image', 1, '/attachments/test_cleanup_recent.webp' from n_recent
                union all
                select id, 'image', 1, '/attachments/test_cleanup_expired.webp' from n_expired
                union all
                select id, 'image', 1, '/attachments/test_cleanup_missing.webp' from n_expired_missing
                """.trimIndent()
            )

            val success = cleanupExpiredTrash(batchSize = 1L, retentionDays = 1)
            assertTrue(success)

            val remainingNotes = query<NoteIdRow>("select id from notes order by id").toList()
            assertEquals(2, remainingNotes.size)

            assertTrue(SystemFileSystem.exists(activeFile))
            assertTrue(SystemFileSystem.exists(recentFile))
            assertFalse(SystemFileSystem.exists(expiredFile))
        } finally {
            SystemFileSystem.delete(activeFile, mustExist = false)
            SystemFileSystem.delete(recentFile, mustExist = false)
            SystemFileSystem.delete(expiredFile, mustExist = false)
        }
    }

    private fun createDummyFile(path: Path) {
        SystemFileSystem.sink(path).use { }
    }

    private fun withTestPgDatabase(
        block: suspend PgConnection.() -> Unit,
    ) = runPollEventLoop(Select) {
        val env = loadDbEnv(
            defaultHost = "127.0.0.1",
            defaultPort = 5432,
            defaultUser = System.getenv("POSTGRES_USER") ?: error("no value found: POSTGRES_USER"),
            defaultPassword = System.getenv("POSTGRES_PASSWORD") ?: error("no value found: POSTGRES_PASSWORD"),
            defaultDatabase = System.getenv("POSTGRES_DB") ?: error("no value found: POSTGRES_DB"),
        )

        withTimeout(5.seconds) {
            val conn = openPgConnection(env)
            try {
                conn.block()
            } finally {
                conn.dropAllTables()
                conn.close()
            }
        }
    }
}
