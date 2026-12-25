package kio.note.shared

import kio.async.io.getEnv
import kio.postgres.conn.PgConnection
import kio.postgres.conn.PgConnectionPool
import kio.postgres.conn.openPgConnection
import kotlinx.coroutines.CoroutineScope

class DbEnv(
    val postgresHost: String,
    val postgresPort: Int,
    val postgresUser: String,
    val postgresPassword: String,
    val postgresDatabase: String,
)

fun loadDbEnv(
    defaultHost: String = "127.0.0.1",
    defaultPort: Int = 5432,
    defaultUser: String = "postgres",
    defaultPassword: String = "",
    defaultDatabase: String = "knote",
): DbEnv = DbEnv(
    postgresHost = getEnv("POSTGRES_HOST") ?: defaultHost,
    postgresPort = getEnv("POSTGRES_PORT")?.toIntOrNull() ?: defaultPort,
    postgresUser = getEnv("POSTGRES_USER") ?: defaultUser,
    postgresPassword = getEnv("POSTGRES_PASSWORD") ?: defaultPassword,
    postgresDatabase = getEnv("POSTGRES_DB") ?: defaultDatabase,
)

fun requireDbEnv(): DbEnv = DbEnv(
    postgresHost = getEnv("POSTGRES_HOST") ?: error("POSTGRES_HOST not provide"),
    postgresPort = getEnv("POSTGRES_PORT")?.toIntOrNull() ?: error("POSTGRES_PORT not provide"),
    postgresUser = getEnv("POSTGRES_USER") ?: error("POSTGRES_USER not provide"),
    postgresPassword = getEnv("POSTGRES_PASSWORD") ?: error("POSTGRES_PASSWORD not provide"),
    postgresDatabase = getEnv("POSTGRES_DB") ?: error("POSTGRES_DB not provide"),
)

suspend fun CoroutineScope.openPgConnection(env: DbEnv): PgConnection {
    return openPgConnection(
        env.postgresHost,
        env.postgresPort,
        env.postgresUser,
        env.postgresPassword,
        env.postgresDatabase,
    )
}

fun CoroutineScope.createPgPool(env: DbEnv, maxConnections: Int = 3): PgConnectionPool {
    return PgConnectionPool(maxConnections) {
        openPgConnection(env)
    }
}
