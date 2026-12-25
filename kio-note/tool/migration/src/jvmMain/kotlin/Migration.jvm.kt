import kio.note.shared.DbEnv
import java.io.File

internal actual suspend fun recordSchemaTo(
    path: String,
    env: DbEnv,
) {
    val targetFile = File(path)
    targetFile.parentFile?.mkdirs()

    val processBuilder = ProcessBuilder(
        "pg_dump",
        "--host", env.postgresHost,
        "--port", env.postgresPort.toString(),
        "--username", env.postgresUser,
        "--dbname", env.postgresDatabase,
        "--schema-only",
        "--no-owner",
        "--no-privileges",
        "--exclude-table=schema_migrations",
        "--file", targetFile.absolutePath,
    )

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
