import kio.chat.db.migrations
import kio.postgres.migration.MigrationResult
import kio.postgres.migration.migrate
import kio.shared.DbSchema
import kio.shared.loadDbEnv
import kio.shared.openPgConnection
import kio.shared.recordSchemaTo
import kio.shared.useSchema
import kotlinx.coroutines.CoroutineScope

suspend fun CoroutineScope.doMigration(): Boolean {
    val env = loadDbEnv()
    val conn = openPgConnection(env)

    val result = try {
        conn.useSchema(DbSchema.CHAT, createIfMissing = true)
        conn.migrate(migrations) { migrated ->
            recordSchemaTo(
                path = "./schema/schema_v${migrated.version}_${migrated.name.replace(' ', '_')}.sql",
                env = env,
                schema = DbSchema.CHAT,
            )
        }
    } finally {
        conn.close()
    }
    if (result is MigrationResult.Error) println("Migration failed: $result")
    return result is MigrationResult.Success
}
