package kio.shared

actual suspend fun recordSchemaTo(
    path: String,
    env: DbEnv,
    schema: DbSchema?,
) {
    // Linux implementation pending
}
