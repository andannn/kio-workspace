package kio.auth.sdk

import kotlinx.coroutines.currentCoroutineContext
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

data class AuthUser(
    val userId: Long,
    val username: String,
)

data class AuthConfig(
    val authBaseUrl: String,
    val serviceBaseUrl: String,
    val verifyHost: String = "127.0.0.1",
    val verifyPort: Int = 8082,
    val cookieName: String = "session",
    val cacheTtl: Duration = 30.seconds,
)

suspend fun requireAuthUser(): AuthUser =
    checkNotNull(currentCoroutineContext()[CoroutineAuthUser]?.user) {
        "No AuthUser in current CoroutineContext; make sure AuthSession() interceptor is installed."
    }

internal data class CoroutineAuthUser(
    val user: AuthUser,
) : AbstractCoroutineContextElement(CoroutineAuthUser) {
    companion object Key : CoroutineContext.Key<CoroutineAuthUser>
}
