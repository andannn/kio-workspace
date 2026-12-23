import kio.note.db.migrations
import kio.note.shared.DbEnv
import kio.note.shared.openPgConnection
import kio.note.shared.requireDbEnv
import kio.postgres.migration.MigrationResult
import kio.postgres.migration.migrate
import kotlinx.coroutines.CoroutineScope

suspend fun CoroutineScope.doMigration(): Boolean {
    val env = requireDbEnv()
    val conn = openPgConnection(env)

    val result = try {
        conn.migrate(migrations) { migrated ->
            recordSchemaTo(
                path = "./schema/schema_v${migrated.version}_${migrated.name.replace(' ', '_')}.sql",
                env = env,
            )
        }
    } finally {
        conn.close()
    }

    if (result is MigrationResult.Error) {
        println("Migration Failed, reason: $result")
    }

    return result is MigrationResult.Success
}

internal expect suspend fun recordSchemaTo(
    path: String,
    env: DbEnv,
)
