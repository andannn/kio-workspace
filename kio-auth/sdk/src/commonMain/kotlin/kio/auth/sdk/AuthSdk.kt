package kio.auth.sdk

import kio.shared.KIO_AUTH_HOST
import kio.shared.KIO_AUTH_INTERNAL_PORT
import kotlinx.coroutines.currentCoroutineContext
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

data class AuthUser(
    val userId: Long,
    val username: String,
    val nickname: String = username,
)

data class AuthConfig(
    val authBaseUrl: String,
    val serviceBaseUrl: String,
    val verifyHost: String = KIO_AUTH_HOST,
    val verifyPort: Int = KIO_AUTH_INTERNAL_PORT,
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
