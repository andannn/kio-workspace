package kio.shared

expect suspend fun recordSchemaTo(
    path: String,
    env: DbEnv,
)
