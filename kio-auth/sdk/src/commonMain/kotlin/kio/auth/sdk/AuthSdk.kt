package kio.auth.sdk

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.serialization.Serializable
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext

@Serializable
data class AuthUser(
    val userId: Long,
)

@Serializable
data class UserProfile(
    val userId: Long,
    val username: String,
    val nickname: String = username,
    val avatarKey: String? = null,
) {
    fun avatarUrl(authBaseUrl: String): String? =
        avatarKey?.let { "${authBaseUrl.trimEnd('/')}/avatars/$it" }
}

data class AuthConfig(
    val authBaseUrl: String,
    val serviceBaseUrl: String,
    val cookieName: String = "session",
)

suspend fun requireAuthUser(): AuthUser =
    checkNotNull(currentCoroutineContext()[CoroutineAuthUser]?.user) {
        "No AuthUser in current CoroutineContext; make sure AuthSession() interceptor is installed."
    }

suspend fun requireAuthUserOrNull(): AuthUser? = currentCoroutineContext()[CoroutineAuthUser]?.user

internal data class CoroutineAuthUser(
    val user: AuthUser,
) : AbstractCoroutineContextElement(CoroutineAuthUser) {
    companion object Key : CoroutineContext.Key<CoroutineAuthUser>
}
