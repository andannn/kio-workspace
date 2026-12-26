import kio.chat.db.migrations
import kio.postgres.migration.MigrationResult
import kio.postgres.migration.migrate
import kio.shared.DbEnv
import kio.shared.loadDbEnv
import kio.shared.openPgConnection
import kotlinx.coroutines.CoroutineScope

suspend fun CoroutineScope.doMigration(): Boolean {
    val env = loadDbEnv(defaultDatabase = "kio_chat")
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
    if (result is MigrationResult.Error) println("Migration failed: $result")
    return result is MigrationResult.Success
}

internal expect suspend fun recordSchemaTo(
    path: String,
    env: DbEnv,
)
