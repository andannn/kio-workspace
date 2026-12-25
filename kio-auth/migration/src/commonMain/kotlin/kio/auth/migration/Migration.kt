package kio.auth.migration

import kio.async.io.getEnv
import kio.postgres.conn.openPgConnection
import kio.postgres.migration.MigrationResult
import kio.postgres.migration.migrate
import kotlinx.coroutines.CoroutineScope

suspend fun CoroutineScope.doMigration(): Boolean {
    val host = getEnv("POSTGRES_HOST") ?: error("POSTGRES_HOST not provided")
    val port = getEnv("POSTGRES_PORT")?.toIntOrNull() ?: error("POSTGRES_PORT not provided")
    val user = getEnv("POSTGRES_USER") ?: error("POSTGRES_USER not provided")
    val password = getEnv("POSTGRES_PASSWORD") ?: error("POSTGRES_PASSWORD not provided")
    val database = getEnv("POSTGRES_DB") ?: error("POSTGRES_DB not provided")

    val conn = openPgConnection(host, port, user, password, database)

    val result = try {
        conn.migrate(migrations)
    } finally {
        conn.close()
    }

    if (result is MigrationResult.Error) {
        println("Migration failed, reason: $result")
    }

    return result is MigrationResult.Success
}
