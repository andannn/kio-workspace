package kio.auth.sdk

import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.encodeURLParameter
import kio.http.CallContext
import kio.http.CallInterceptor
import kio.http.requestCookies
import kio.http.respond
import kotlinx.coroutines.withContext

fun AuthSession(
    config: AuthConfig,
    client: AuthClient,
): CallInterceptor = CallInterceptor { call, proceed ->
    val sessionId = call.requestCookies()[config.cookieName]
    val user = if (sessionId.isNullOrBlank()) null else client.getSessionUser(sessionId)

    if (user == null) {
        call.respondUnauthorizedRedirect(config)
    } else {
        withContext(CoroutineAuthUser(user)) {
            proceed(call)
        }
    }
}

fun OptionalAuthSession(
    config: AuthConfig,
    client: AuthClient,
): CallInterceptor = CallInterceptor { call, proceed ->
    val sessionId = call.requestCookies()[config.cookieName]
    val user = if (sessionId.isNullOrBlank()) null else client.getSessionUser(sessionId)

    if (user == null) {
        proceed(call)
    } else {
        withContext(CoroutineAuthUser(user)) {
            proceed(call)
        }
    }
}

suspend fun CallContext.respondUnauthorizedRedirect(config: AuthConfig) {
    val accept = requestHeaders[HttpHeaders.Accept].orEmpty()
    if (accept.contains("application/json", ignoreCase = true) &&
        !accept.contains("text/html", ignoreCase = true)
    ) {
        respond(HttpStatusCode.Unauthorized)
        return
    }

    val loginUrl = "${config.authBaseUrl.trimEnd('/')}/login?redirect=${config.serviceBaseUrl.encodeURLParameter()}"

    if (requestHeaders["HX-Request"] == "true") {
        respond(
            HttpStatusCode.Unauthorized,
            configHeaders = {
                append("HX-Redirect", loginUrl)
            },
        )
    } else {
        respond(
            HttpStatusCode.Found,
            configHeaders = {
                append("Location", loginUrl)
            },
        )
    }
}
