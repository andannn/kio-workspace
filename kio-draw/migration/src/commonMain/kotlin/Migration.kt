import kio.draw.db.migrations
import kio.postgres.migration.MigrationResult
import kio.postgres.migration.migrate
import kio.shared.openPgConnection
import kio.shared.recordSchemaTo
import kio.shared.requireDbEnv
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
