package kio.draw

import io.ktor.http.HttpHeaders
import kio.async.io.ServerSocket
import kio.async.io.getEnv
import kio.auth.sdk.AuthConfig
import kio.auth.sdk.AuthSession
import kio.draw.database.DrawingRepository
import kio.draw.page.drawMainPage
import kio.http.*
import kio.shared.CURRENT_DATA_SOURCE
import kio.shared.DataSourceType
import kio.shared.DbEnv
import kio.shared.KIO_AUTH_PUBLIC_PORT
import kio.shared.KIO_DRAW_PORT
import kio.shared.createPgPool
import kio.shared.httpServer
import kio.shared.loadDbEnv
import kio.tls.pem
import kio.tls.withServerTls
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.withContext
import kotlin.uuid.Uuid

private val DATA_SOURCE = CURRENT_DATA_SOURCE

class DrawEnv(
    val db: DbEnv,
    val tlsCert: String,
    val tlsKey: String,
)

suspend fun CoroutineScope.drawApp(serverSocket: ServerSocket) {
    val env = loadEnv()
    val authConfig = loadDrawAuthConfig(DATA_SOURCE)

    setupServer(dataSource = DATA_SOURCE, serverSocket = serverSocket, env = env) { repo ->
        context(repo, authConfig) {
            inject(
                CallId { Uuid.random().toString() },
                DefaultExceptionHandler,
                LoggerInterceptor(),
            ) {
                inject(AuthSession(authConfig)) {
                    get("/") { call -> call.drawMainPage() }

                    drawingsRoute()
                }

                staticResource(
                    remotePath = "/",
                    basePackage = "resource",
                    configHeaders = {
                        append(HttpHeaders.CacheControl, "no-cache")
                    }
                )
            }
        }
    }
}

private suspend fun CoroutineScope.setupServer(
    dataSource: DataSourceType,
    serverSocket: ServerSocket,
    env: DrawEnv,
    block: suspend Route.(repo: DrawingRepository) -> Unit,
) {
    val repo = DrawingRepository(createPgPool(env.db))
    when (dataSource) {
        DataSourceType.LOCAL_DB -> {
            httpServer(serverSocket = serverSocket) {
                block(repo)
            }
        }

        DataSourceType.PRODUCTION -> {
            httpServer(
                serverSocket = serverSocket,
                loggingBackEnd = AsyncLoggingBackEnd(this, enableTrace = true),
                connectionWrapper = {
                    withServerTls(
                        env.tlsCert.pem,
                        env.tlsKey.pem,
                        supportAlpnProtocols = listOf("h2", "http/1.1"),
                    )
                },
            ) {
                block(repo)
            }
        }
    }
}

private fun loadDrawAuthConfig(dataSource: DataSourceType): AuthConfig = when (dataSource) {
    DataSourceType.PRODUCTION -> AuthConfig(
        authBaseUrl = "https://kauth.andannn.duckdns.org",
        serviceBaseUrl = "https://kdraw.andannn.duckdns.org",
    )

    DataSourceType.LOCAL_DB -> AuthConfig(
        authBaseUrl = "http://127.0.0.1:$KIO_AUTH_PUBLIC_PORT",
        serviceBaseUrl = "http://127.0.0.1:$KIO_DRAW_PORT",
    )
}

private fun loadEnv() = DrawEnv(
    db = loadDbEnv(defaultDatabase = "kio_draw"),
    tlsCert = getEnv("TLS_CERT") ?: "",
    tlsKey = getEnv("TLS_KEY") ?: "",
)

private fun LoggerInterceptor(): CallInterceptor = CallInterceptor { context, proceed ->
    val newLogger = currentLoggingBackend().newLogger("Call", mapOf("CallId" to currentCallId()))
    withContext(CoroutineLogger(newLogger)) {
        proceed(context)
    }
}
