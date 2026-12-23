import kio.note.db.migrations
import kio.note.shared.openPgConnection
import kio.note.shared.requireDbEnv
import kio.postgres.migration.MigrationResult
import kio.postgres.migration.migrate
import kotlinx.coroutines.CoroutineScope

suspend fun CoroutineScope.doMigration(): Boolean {
    val conn = openPgConnection(requireDbEnv())

    val result = conn.migrate(migrations)

    conn.close()

    if (result is MigrationResult.Error) {
        println("Migration Failed, reason: $result")
    }

    return result is MigrationResult.Success
}
