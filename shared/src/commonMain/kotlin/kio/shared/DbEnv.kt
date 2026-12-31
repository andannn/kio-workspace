package kio.shared

import kio.async.io.connectFirstAvailable
import kio.async.io.getEnv
import kio.async.io.resolveDns
import kio.postgres.conn.PgConnection
import kio.postgres.conn.PgConnectionPool
import kio.postgres.conn.asPgConnection
import kio.postgres.conn.exec
import kotlinx.coroutines.CoroutineScope

const val DEFAULT_POSTGRES_DATABASE = "kio"

enum class DbSchema(val schemaName: String) {
    AUTH("auth"),
    CHAT("chat"),
    NOTE("note"),
}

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
    defaultDatabase: String = DEFAULT_POSTGRES_DATABASE,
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

suspend fun PgConnection.useSchema(schema: DbSchema, createIfMissing: Boolean = false) {
    if (createIfMissing) {
        exec("CREATE SCHEMA IF NOT EXISTS ${schema.schemaName}")
    }
    exec("SET search_path TO ${schema.schemaName}, public")
}

suspend fun CoroutineScope.openPgConnection(env: DbEnv, schema: DbSchema? = null): PgConnection {
    val addresses = resolveDns(env.postgresHost, env.postgresPort).getOrThrow()
    val socket = connectFirstAvailable(addresses).getOrThrow()
    val conn = socket.asPgConnection(
        scope = this,
        user = env.postgresUser,
        password = env.postgresPassword,
        database = env.postgresDatabase,
    )
    if (schema != null) {
        conn.useSchema(schema)
    }
    return conn
}

fun CoroutineScope.createPgPool(
    env: DbEnv,
    maxConnections: Int = 3,
    schema: DbSchema? = null,
): PgConnectionPool {
    return PgConnectionPool(maxConnections) {
        openPgConnection(env, schema = schema)
    }
}
