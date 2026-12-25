package kio.note

import io.ktor.http.HttpHeaders
import kio.shared.CURRENT_DATA_SOURCE
import kio.shared.DataSourceType
import kio.shared.httpServer
import kio.async.io.ServerSocket
import kio.async.io.getEnv
import kio.http.*
import kio.note.domain.MockRepositoryImpl
import kio.note.domain.Repository
import kio.note.page.noteMainPage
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

    setupServer(dataSource = DATA_SOURCE, serverSocket, env) { repo ->
        context(repo) {
            inject(
                CallId { Uuid.random().toString() },
                DefaultExceptionHandler,
                LoggerInterceptor(),
            ) {
                notesLogin()

                inject(AuthSession()) {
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
    block: suspend Route.(repo: Repository) -> Unit
) {
    when (dataSource) {
        DataSourceType.MOCK -> {
            httpServer(
                serverSocket = serverSocket,
            ) {
                val repo = MockRepositoryImpl()
                block(repo)
            }
        }

        DataSourceType.LOCAL_DB -> {
            val repo = Repository(createPgPool(env.db))
            httpServer(serverSocket = serverSocket) {
                block(repo)
            }
        }

        DataSourceType.PRODUCTION -> {
            val repo = Repository(createPgPool(env.db))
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
                block(repo)
            }
        }
    }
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
