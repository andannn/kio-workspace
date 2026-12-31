package kio.chat

import io.ktor.http.*
import kio.async.io.ServerSocket
import kio.async.io.getEnv
import kio.auth.sdk.AuthClient
import kio.auth.sdk.AuthConfig
import kio.auth.sdk.AuthSession
import kio.auth.sdk.requireAuthUser
import kio.chat.domain.Repository
import kio.chat.page.chatDownloadPage
import kio.chat.page.chatMainPage
import kio.chat.util.Config
import kio.chat.util.Env
import kio.http.*
import kio.logger.*
import kio.shared.CURRENT_DATA_SOURCE
import kio.shared.DataSourceType
import kio.shared.KIO_AUTH_PUBLIC_PORT
import kio.shared.KIO_CHAT_PORT
import kio.shared.createPgPool
import kio.shared.httpServer
import kio.shared.loadDbEnv
import kio.tls.pem
import kio.tls.withServerTls
import kotlinx.serialization.json.Json
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.withContext
import kotlin.uuid.Uuid

private val DATA_SOURCE = CURRENT_DATA_SOURCE

suspend fun CoroutineScope.chatApp(serverSocket: ServerSocket) {
    val env = loadEnv()
    val authConfig = loadChatAuthConfig(DATA_SOURCE)
    val client = AuthClient(authConfig)
    setupServer(dataSource = DATA_SOURCE, serverSocket, env) { repo ->
        context(repo, authConfig, client) {
            inject(
                CallId { Uuid.random().toString() },
                LoggerInterceptor()
            ) {
                get("/download") { call -> call.chatDownloadPage() }

                get("/app/version") { call ->
                    call.respondText(
                        Json.encodeToString(Config.ANDROID_APP_VERSION),
                        contentType = ContentType.Application.Json,
                        configHeaders = { append(HttpHeaders.CacheControl, "no-store") },
                    )
                }

                inject(AuthSession(authConfig, client), SyncUserInterceptor(repo)) {
                    get("/") { call -> call.chatMainPage() }
                    roomRoute()
                    websocket("/events") { c -> c.handleObserveUserEvent() }

                    staticResource(
                        remotePath = "/attachments",
                        basePackage = "data/uploads",
                        configHeaders = { path ->
                            append(HttpHeaders.CacheControl, "public, max-age=31536000, immutable")
                            if (path.parent?.name == "file") {
                                append(HttpHeaders.ContentDisposition, "attachment")
                                append("X-Content-Type-Options", "nosniff")
                            }
                        }
                    )
                }

                staticResource(
                    remotePath = "/downloads",
                    basePackage = Config.APK_DOWNLOAD_DIRECTORY,
                    index = null,
                    configHeaders = {
                        append(HttpHeaders.CacheControl, "no-cache")
                        append(HttpHeaders.ContentDisposition, "attachment; filename=\"kio-chat.apk\"")
                    },
                )

                staticResource(
                    remotePath = "/",
                    basePackage = "resource",
                    configHeaders = {
//                        append(HttpHeaders.CacheControl, "public, max-age=31536000, immutable")
                    }
                )
            }
        }
    }
}

private suspend fun CoroutineScope.setupServer(
    dataSource: DataSourceType,
    serverSocket: ServerSocket, env: Env,
    block: suspend Route.(Repository) -> Unit
) {
    when (dataSource) {
        DataSourceType.LOCAL_DB -> {
            val pool = createPgPool(env.db)
            try {
                val repo = Repository(pool)
                val watchJob = with (repo) { startWatchingMessageEvent() }
                httpServer(
                    serverSocket = serverSocket,
                    loggingBackEnd = AsyncLoggingBackEnd(this, enableTrace = true),
                ) { block(repo) }
                watchJob.join()
            } finally {
                withContext(kotlinx.coroutines.NonCancellable) { pool.close() }
            }
        }

        DataSourceType.PRODUCTION -> {
            val pool = createPgPool(env.db)
            try {
                val repo = Repository(pool)
                val watchJob = with (repo) { startWatchingMessageEvent() }
                httpServer(
                    serverSocket = serverSocket,
                    loggingBackEnd = AsyncLoggingBackEnd(this, enableTrace = false),
                    connectionWrapper = {
                        withServerTls(
                            env.tlsCert.pem,
                            env.tlsKey.pem,
                            supportAlpnProtocols = listOf("h2", "http/1.1")
                        )
                    },
                ) { block(repo) }
                watchJob.join()
            } finally {
                withContext(kotlinx.coroutines.NonCancellable) { pool.close() }
            }
        }
    }
}

private fun loadChatAuthConfig(dataSource: DataSourceType): AuthConfig = when (dataSource) {
    DataSourceType.PRODUCTION -> AuthConfig(
        authBaseUrl = "https://kauth.andannn.duckdns.org",
        serviceBaseUrl = "https://kchat.andannn.duckdns.org",
    )

    DataSourceType.LOCAL_DB -> AuthConfig(
        authBaseUrl = "http://127.0.0.1:$KIO_AUTH_PUBLIC_PORT",
        serviceBaseUrl = "http://127.0.0.1:$KIO_CHAT_PORT",
    )
}

private fun SyncUserInterceptor(repo: Repository): CallInterceptor {
    val syncedUsers = mutableMapOf<Long, Pair<String, String>>()
    return CallInterceptor { context, proceed ->
        val user = requireAuthUser()
        val snapshot = user.username to user.nickname
        if (syncedUsers[user.userId] != snapshot) {
            repo.upsertUser(user.userId, user.username, user.nickname)
            syncedUsers[user.userId] = snapshot
        }
        proceed(context)
    }
}

private fun loadEnv() = Env(
    db = loadDbEnv(defaultDatabase = "kio_chat"),
    tlsCert = getEnv("TLS_CERT") ?: "",
    tlsKey = getEnv("TLS_KEY") ?: "",
)

private fun LoggerInterceptor(): CallInterceptor = CallInterceptor { context, proceed ->
    val newLogger = currentLoggingBackend().newLogger("Call", mapOf("CallId" to currentCallId()))
    withContext(CoroutineLogger(newLogger)) {
        proceed(context)
    }
}
