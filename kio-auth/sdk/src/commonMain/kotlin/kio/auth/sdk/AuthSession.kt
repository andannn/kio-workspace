package kio.auth.sdk

import io.ktor.http.HttpStatusCode
import io.ktor.http.encodeURLParameter
import kio.http.CallContext
import kio.http.CallInterceptor
import kio.http.requestCookies
import kio.http.respond
import kotlinx.coroutines.withContext

fun AuthSession(
    config: AuthConfig,
    verify: suspend (String) -> AuthUser? = sessionVerifier(config),
): CallInterceptor = CallInterceptor { call, proceed ->
    val sessionId = call.requestCookies()[config.cookieName]
    val user = if (sessionId.isNullOrBlank()) null else verify(sessionId)

    if (user == null) {
        call.respondUnauthorizedRedirect(config)
    } else {
        withContext(CoroutineAuthUser(user)) {
            proceed(call)
        }
    }
}

private suspend fun CallContext.respondUnauthorizedRedirect(config: AuthConfig) {
    val loginBase = config.authBaseUrl.trimEnd('/') + "/login"
    val loginUrl = if (config.serviceBaseUrl.isNullOrBlank()) {
        loginBase
    } else {
        "$loginBase?redirect=${config.serviceBaseUrl.encodeURLParameter()}"
    }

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
