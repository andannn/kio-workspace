package kio.auth

import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import kio.async.io.ServerSocket
import kio.auth.internal.findSessionUser
import kio.shared.CURRENT_DATA_SOURCE
import kio.shared.DataSourceType
import kio.shared.DbSchema
import kio.shared.createPgPool
import kio.shared.httpServer
import kio.logger.AsyncLoggingBackEnd
import kio.http.CallContext
import kio.http.CallId
import kio.http.DefaultExceptionHandler
import kio.http.Route
import kio.http.get
import kio.http.respond
import kio.http.staticResource
import kio.tls.pem
import kio.tls.withServerTls
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.uuid.Uuid

private val DATA_SOURCE = CURRENT_DATA_SOURCE

suspend fun CoroutineScope.authApp(
    publicSocket: ServerSocket,
    internalSocket: ServerSocket,
    env: AuthEnv = loadAuthEnv(),
) = coroutineScope {
    val pool = createPgPool(env.db, maxConnections = 5, schema = DbSchema.AUTH)
    val repo = AuthRepository(pool)
    val emailSender = EmailVerificationSender(DATA_SOURCE, repo, env.smtp)

    launch {
        httpServer(serverSocket = internalSocket) {
            context(repo) {
                inject(CallId { Uuid.random().toString() }, DefaultExceptionHandler) {
                    authInternalRoutes()
                }
            }
        }
    }

    setupServer(
        dataSource = DATA_SOURCE,
        serverSocket = publicSocket,
        env = env,
    ) {
        context(repo) {
            inject(
                CallId { Uuid.random().toString() },
                DefaultExceptionHandler,
            ) {
                val cookieSecure = DATA_SOURCE == DataSourceType.PRODUCTION
                get("/") { call -> call.handleRoot() }
                logoutRoutes(
                    env = env,
                    cookieSecure = cookieSecure,
                )
                loginRoutes(
                    env = env,
                    emailSender = emailSender,
                    cookieSecure = cookieSecure,
                )
                registerRoutes(
                    env = env,
                    cookieSecure = cookieSecure,
                )
                passwordResetRoutes(emailSender = emailSender)
                accountRoutes(emailSender = emailSender)
                assetlinksRoutes()

                staticResource(
                    remotePath = "/",
                    basePackage = "resource",
                    configHeaders = {
                        append(HttpHeaders.CacheControl, "no-cache")
                    },
                )
            }
        }
    }
}

private suspend fun CoroutineScope.setupServer(
    dataSource: DataSourceType,
    serverSocket: ServerSocket,
    env: AuthEnv,
    block: suspend Route.() -> Unit,
) {
    when (dataSource) {
        DataSourceType.LOCAL_DB -> {
            httpServer(serverSocket = serverSocket) {
                block()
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
                block()
            }
        }
    }
}


context(repo: AuthRepository)
private suspend fun CallContext.handleRoot() {
    val target = if (findSessionUser() != null) "/account" else "/login"
    respond(HttpStatusCode.Found, configHeaders = { append("Location", target) })
}
