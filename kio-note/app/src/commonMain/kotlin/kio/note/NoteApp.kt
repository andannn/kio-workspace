package kio.note

import io.ktor.http.HttpHeaders
import kio.auth.sdk.AuthConfig
import kio.auth.sdk.AuthSession
import kio.shared.CURRENT_DATA_SOURCE
import kio.shared.DataSourceType
import kio.shared.KIO_AUTH_PUBLIC_PORT
import kio.shared.KIO_NOTE_PORT
import kio.shared.httpServer
import kio.async.io.ServerSocket
import kio.async.io.getEnv
import kio.auth.sdk.AuthClient
import kio.http.*
import kio.logger.*
import kio.note.domain.Repository
import kio.note.page.noteMainPage
import kio.shared.DbSchema
import kio.shared.createPgPool
import kio.shared.loadDbEnv
import kio.note.util.Env
import kio.tls.pem
import kio.tls.withServerTls
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.withContext
import kotlin.uuid.Uuid

private val DATA_SOURCE = CURRENT_DATA_SOURCE

suspend fun CoroutineScope.noteApp(serverSocket: ServerSocket) {
    val env = loadEnv()
    val authConfig = loadNoteAuthConfig(DATA_SOURCE)

    setupServer(dataSource = DATA_SOURCE, serverSocket, env) { repo, client ->
        context(repo, authConfig, client) {
            inject(
                CallId { Uuid.random().toString() },
                DefaultExceptionHandler,
                LoggerInterceptor(),
            ) {
                inject(AuthSession(authConfig, client)) {
                    get("/") { call -> call.noteMainPage() }

                    notesRoute()

                    staticResource(
                        remotePath = "/attachments",
                        basePackage = "data/uploads",
                        configHeaders = {
                            append(HttpHeaders.CacheControl, "public, max-age=31536000, immutable")
                        }
                    )
                }

                staticResource(
                    remotePath = "/",
                    basePackage = "resource",
                    configHeaders = {
                        append(HttpHeaders.CacheControl, "public, max-age=31536000, immutable")
                    }
                )
            }
        }
    }
}

private suspend fun CoroutineScope.setupServer(
    dataSource: DataSourceType,
    serverSocket: ServerSocket, env: Env,
    block: suspend Route.(repo: Repository, client: AuthClient) -> Unit
) {
    when (dataSource) {
        DataSourceType.LOCAL_DB -> {
            val pool = createPgPool(env.db, schema = DbSchema.NOTE)
            val repo = Repository(pool)
            val authClient = AuthClient(pool)
            httpServer(serverSocket = serverSocket) {
                block(repo, authClient)
            }
        }

        DataSourceType.PRODUCTION -> {
            val pool = createPgPool(env.db, schema = DbSchema.NOTE)
            val repo = Repository(pool)
            val authClient = AuthClient(pool)
            httpServer(
                serverSocket = serverSocket,
                loggingBackEnd = AsyncLoggingBackEnd(this, enableTrace = true),
                connectionWrapper = {
                    withServerTls(
                        env.tlsCert.pem,
                        env.tlsKey.pem,
                        supportAlpnProtocols = listOf("h2", "http/1.1")
                    )
                },
            ) {
                block(repo, authClient)
            }
        }
    }
}

private fun loadNoteAuthConfig(dataSource: DataSourceType): AuthConfig = when (dataSource) {
    DataSourceType.PRODUCTION -> AuthConfig(
        authBaseUrl = "https://kauth.andannn.duckdns.org",
        serviceBaseUrl = "https://knote.andannn.duckdns.org",
    )

    DataSourceType.LOCAL_DB -> AuthConfig(
        authBaseUrl = "http://127.0.0.1:$KIO_AUTH_PUBLIC_PORT",
        serviceBaseUrl = "http://127.0.0.1:$KIO_NOTE_PORT",
    )
}

private fun loadEnv() = Env(
    db = loadDbEnv(),
    tlsCert = getEnv("TLS_CERT") ?: "",
    tlsKey = getEnv("TLS_KEY") ?: "",
)

private fun LoggerInterceptor(): CallInterceptor = CallInterceptor { context, proceed ->
    val newLogger = currentLoggingBackend().newLogger("Call", mapOf("CallId" to currentCallId()))
    withContext(CoroutineLogger(newLogger)) {
        proceed(context)
    }
}
