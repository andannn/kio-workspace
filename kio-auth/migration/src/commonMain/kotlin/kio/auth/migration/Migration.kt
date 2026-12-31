package kio.auth.migration

import kio.postgres.migration.MigrationResult
import kio.postgres.migration.migrate
import kio.shared.DbSchema
import kio.shared.openPgConnection
import kio.shared.requireDbEnv
import kio.shared.useSchema
import kotlinx.coroutines.CoroutineScope

suspend fun CoroutineScope.doMigration(): Boolean {
    val env = requireDbEnv()
    val conn = openPgConnection(env)

    val result = try {
        conn.useSchema(DbSchema.AUTH, createIfMissing = true)
        conn.migrate(migrations)
    } finally {
        conn.close()
    }

    if (result is MigrationResult.Error) {
        println("Migration failed, reason: $result")
    }

    return result is MigrationResult.Success
}
