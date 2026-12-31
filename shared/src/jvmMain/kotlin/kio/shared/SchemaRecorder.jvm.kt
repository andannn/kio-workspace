package kio.shared

import java.io.File

actual suspend fun recordSchemaTo(
    path: String,
    env: DbEnv,
    schema: DbSchema?,
) {
    val targetFile = File(path)
    targetFile.parentFile?.mkdirs()

    val args = mutableListOf(
        "pg_dump",
        "--host", env.postgresHost,
        "--port", env.postgresPort.toString(),
        "--username", env.postgresUser,
        "--dbname", env.postgresDatabase,
        "--schema-only",
        "--no-owner",
        "--no-privileges",
    )
    if (schema != null) {
        args.addAll(listOf("--schema", schema.schemaName, "--exclude-table=${schema.schemaName}.schema_migrations"))
    } else {
        args.add("--exclude-table=schema_migrations")
    }
    args.addAll(listOf("--file", targetFile.absolutePath))

    val processBuilder = ProcessBuilder(args)

    if (env.postgresPassword.isNotEmpty()) {
        processBuilder.environment()["PGPASSWORD"] = env.postgresPassword
    }
    processBuilder.redirectErrorStream(true)

    val process = processBuilder.start()
    val exitCode = process.waitFor()
    if (exitCode != 0) {
        val errorMsg = process.inputStream.bufferedReader().readText()
        System.err.println("pg_dump failed (exit code $exitCode): $errorMsg")
    } else {
        val filteredLines = targetFile.readLines().filterNot { line ->
            line.startsWith("\\restrict ") || line.startsWith("\\unrestrict ")
        }
        targetFile.writeText(filteredLines.joinToString("\n") + "\n")
        println("Recorded schema to: ${targetFile.absolutePath}")
    }
}
