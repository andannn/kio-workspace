package kio.auth

import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import kio.auth.sdk.AuthUser
import kio.http.CallContext
import kio.http.Route
import kio.http.appendCookie
import kio.http.delete
import kio.http.get
import kio.http.post
import kio.http.receiveFormParameters
import kio.http.requestCookies
import kio.http.respond
import kio.http.respondText
import kio.http.route
import kio.postgres.conn.PgConnectionPool
import kio.postgres.conn.useConnection
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.random.Random
import kotlin.uuid.Uuid

private const val CHALLENGE_BYTES = 32
private const val WEBAUTHN_RP_ID = "kauth.andannn.duckdns.org"

private data class AndroidApp(
    val packageName: String,
    val sha256CertFingerprints: List<String>,
)

private val ANDROID_APPS = listOf(
    AndroidApp(
        packageName = "me.andannn.kio.chat",
        sha256CertFingerprints = listOf(
            "DE:CC:3A:18:27:FE:F4:5F:F2:97:8A:30:17:22:12:DF:31:A3:E8:E4:34:92:A1:D5:1E:F9:03:2B:0B:A8:43:4F",
        ),
    ),
)

private val passkeyOptionsJson = Json { encodeDefaults = true }

@Serializable
private data class PasskeyItem(
    val credentialId: String,
    val label: String,
    val createdAt: String,
    val lastUsedAt: String?,
)

@Serializable
private data class RegistrationOptionsJson(
    val challenge: String,
    val rp: RpEntity,
    val user: UserEntity,
    val pubKeyCredParams: List<PubKeyCredParam>,
    val timeout: Long = 60000,
    val attestation: String = "none",
    val authenticatorSelection: AuthenticatorSelection = AuthenticatorSelection(),
    val excludeCredentials: List<ExcludeCredential> = emptyList(),
) {
    @Serializable
    data class AuthenticatorSelection(
        val residentKey: String = "required",
        val requireResidentKey: Boolean = true,
        val userVerification: String = "preferred",
    )

    @Serializable
    data class ExcludeCredential(
        val type: String,
        val id: String,
    )

    @Serializable
    data class PubKeyCredParam(val type: String, val alg: Int)

    @Serializable
    data class RpEntity(val id: String, val name: String)

    @Serializable
    data class UserEntity(val id: String, val name: String, val displayName: String)
}

@Serializable
private data class AuthenticationOptionsJson(
    val challenge: String,
    val rpId: String,
    val timeout: Long = 60000,
    val userVerification: String = "preferred",
    val allowCredentials: List<RegistrationOptionsJson.ExcludeCredential> = emptyList(),
)

@Serializable
private data class AssetLinkStatement(
    val relation: List<String>,
    val target: AssetLinkTarget,
) {
    @Serializable
    data class AssetLinkTarget(
        val namespace: String,
        @SerialName("package_name")
        val packageName: String,
        @SerialName("sha256_cert_fingerprints")
        val sha256CertFingerprints: List<String>,
    )
}

fun Route.passkeyAuthRoutes(
    pool: PgConnectionPool,
    env: AuthEnv,
    cookieSecure: Boolean,
) {
    get("/.well-known/assetlinks.json") { call ->
        call.handleAssetLinks()
    }

    route("auth/passkey/login") {
        post("options") { call -> call.handlePasskeyLoginOptions(pool) }
        post("verify") { call -> call.handlePasskeyLoginVerify(pool, env, cookieSecure) }
    }

    route("auth/passkey") {
        route("register") {
            post("options") { call -> call.handlePasskeyRegisterOptions(pool) }
            post("verify") { call -> call.handlePasskeyRegisterVerify(pool) }
        }
        get("list") { call -> call.handlePasskeyList(pool) }
        delete("{credentialId}") { call -> call.handlePasskeyDelete(pool) }
    }
}

private suspend fun CallContext.handleAssetLinks() {
    val statements = ANDROID_APPS.map { app ->
        AssetLinkStatement(
            relation = listOf(
                "delegate_permission/common.handle_all_urls",
                "delegate_permission/common.get_login_creds",
            ),
            target = AssetLinkStatement.AssetLinkTarget(
                namespace = "android_app",
                packageName = app.packageName,
                sha256CertFingerprints = app.sha256CertFingerprints,
            ),
        )
    }
    respondText(
        Json.encodeToString(statements),
        contentType = ContentType.Application.Json,
        configHeaders = { append(HttpHeaders.CacheControl, "public, max-age=3600") },
    )
}

private suspend fun CallContext.handlePasskeyLoginOptions(pool: PgConnectionPool) {
    val challenge = encodeBase64Url(Random.nextBytes(CHALLENGE_BYTES))
    pool.useConnection { it.createPasskeyChallenge(challenge, userId = null) }
    val options = AuthenticationOptionsJson(
        challenge = challenge,
        rpId = WEBAUTHN_RP_ID,
    )
    respondText(
        passkeyOptionsJson.encodeToString(options),
        contentType = ContentType.Application.Json,
        configHeaders = { append(HttpHeaders.CacheControl, "no-store") },
    )
}

private suspend fun CallContext.handlePasskeyLoginVerify(
    pool: PgConnectionPool,
    env: AuthEnv,
    cookieSecure: Boolean,
) {
    val params = receiveFormParameters()
    val challenge = params["challenge"]
    val responseJson = params["responseJson"]
    if (challenge.isNullOrBlank() || responseJson.isNullOrBlank()) {
        respondText("Invalid request body", status = HttpStatusCode.BadRequest)
        return
    }

    if (!pool.useConnection { it.consumePasskeyChallenge(challenge) }) {
        respondText("Invalid or expired challenge", status = HttpStatusCode.Unauthorized)
        return
    }

    val authResponse = runCatching {
        webAuthnJson.decodeFromString<WebAuthnAuthenticationResponse>(responseJson)
    }.getOrNull()
    if (authResponse == null) {
        respondText("Invalid authentication response", status = HttpStatusCode.BadRequest)
        return
    }

    val stored = pool.useConnection { it.getPasskeyCredentialById(authResponse.id) }
    if (stored == null) {
        respondText("Unknown credential", status = HttpStatusCode.Unauthorized)
        return
    }

    val newSignCount = runCatching {
        verifyAuthenticationResponse(
            authResponse = authResponse,
            expectedChallenge = challenge,
            expectedRpId = WEBAUTHN_RP_ID,
            publicKeyXHex = stored.publicKeyX,
            publicKeyYHex = stored.publicKeyY,
            previousSignCount = stored.signCount,
            allowedOrigins = allowedOrigins(),
        )
    }.getOrElse { e ->
        respondText("Authentication verification failed: ${e.message}", status = HttpStatusCode.Unauthorized)
        return
    }

    val updatedSignCount = maxOf(stored.signCount, newSignCount)
    val sessionId = Uuid.random().toString()
    pool.useConnection {
        it.touchPasskeyCredentialUsage(stored.credentialId, updatedSignCount)
        it.createSession(stored.userId, sessionId, SESSION_TTL_SECONDS)
    }

    respond(
        HttpStatusCode.OK,
        configHeaders = {
            appendCookie(sessionCookie(sessionId, env.cookieDomain, cookieSecure, maxAge = SESSION_TTL_SECONDS.toInt()))
        },
    )
}

private suspend fun CallContext.handlePasskeyRegisterOptions(pool: PgConnectionPool) {
    val authUser = requireSessionUser(pool) ?: return
    val user = pool.useConnection { it.findUserById(authUser.userId) }
    if (user == null) {
        respond(HttpStatusCode.Unauthorized)
        return
    }

    val challenge = encodeBase64Url(Random.nextBytes(CHALLENGE_BYTES))
    val existingCredentials = pool.useConnection {
        it.createPasskeyChallenge(challenge, userId = user.id)
        it.getPasskeyCredentialsByUserId(user.id).map { cred ->
            RegistrationOptionsJson.ExcludeCredential(type = "public-key", id = cred.credentialId)
        }
    }

    val options = RegistrationOptionsJson(
        challenge = challenge,
        rp = RegistrationOptionsJson.RpEntity(id = WEBAUTHN_RP_ID, name = "Kio Auth"),
        user = RegistrationOptionsJson.UserEntity(
            id = encodeBase64Url(user.id.toString().encodeToByteArray()),
            name = user.username,
            displayName = user.nickname,
        ),
        pubKeyCredParams = listOf(RegistrationOptionsJson.PubKeyCredParam(type = "public-key", alg = -7)),
        excludeCredentials = existingCredentials,
    )
    respondText(
        passkeyOptionsJson.encodeToString(options),
        contentType = ContentType.Application.Json,
        configHeaders = { append(HttpHeaders.CacheControl, "no-store") },
    )
}

private suspend fun CallContext.handlePasskeyRegisterVerify(pool: PgConnectionPool) {
    val authUser = requireSessionUser(pool) ?: return
    val params = receiveFormParameters()
    val challenge = params["challenge"]
    val responseJson = params["responseJson"]
    val label = params["label"]?.trim().orEmpty().take(64)
    if (challenge.isNullOrBlank() || responseJson.isNullOrBlank()) {
        respondText("Invalid request body", status = HttpStatusCode.BadRequest)
        return
    }

    if (!pool.useConnection { it.consumePasskeyChallenge(challenge, expectedUserId = authUser.userId) }) {
        respondText("Invalid or expired challenge", status = HttpStatusCode.BadRequest)
        return
    }

    val verified = runCatching {
        verifyRegistrationResponse(
            registrationResponseJson = responseJson,
            expectedChallenge = challenge,
            expectedRpId = WEBAUTHN_RP_ID,
            allowedOrigins = allowedOrigins(),
        )
    }.getOrElse { e ->
        respondText("Registration verification failed: ${e.message}", status = HttpStatusCode.BadRequest)
        return
    }

    pool.useConnection {
        it.upsertPasskeyCredential(
            credentialId = verified.credentialId,
            userId = authUser.userId,
            publicKeyX = verified.publicKeyXHex,
            publicKeyY = verified.publicKeyYHex,
            signCount = verified.signCount,
            label = label,
        )
    }
    respond(HttpStatusCode.OK)
}

private suspend fun CallContext.handlePasskeyList(pool: PgConnectionPool) {
    val authUser = requireSessionUser(pool) ?: return
    val items = pool.useConnection { it.getPasskeyCredentialsByUserId(authUser.userId) }.map {
        PasskeyItem(
            credentialId = it.credentialId,
            label = it.label,
            createdAt = it.createdAt.toString(),
            lastUsedAt = it.lastUsedAt?.toString(),
        )
    }
    respondText(
        Json.encodeToString(items),
        contentType = ContentType.Application.Json,
        configHeaders = { append(HttpHeaders.CacheControl, "no-store") },
    )
}

private suspend fun CallContext.handlePasskeyDelete(pool: PgConnectionPool) {
    val authUser = requireSessionUser(pool) ?: return
    val credentialId = requestParameters["credentialId"]
    if (credentialId.isNullOrBlank()) {
        respond(HttpStatusCode.BadRequest)
        return
    }
    val deleted = pool.useConnection { it.deletePasskeyCredential(credentialId, authUser.userId) }
    if (deleted) {
        respond(HttpStatusCode.OK)
    } else {
        respond(HttpStatusCode.NotFound)
    }
}

private suspend fun CallContext.requireSessionUser(pool: PgConnectionPool): AuthUser? {
    val sessionId = requestCookies()["session"]
    if (sessionId.isNullOrBlank()) {
        respond(HttpStatusCode.Unauthorized)
        return null
    }
    val user = pool.useConnection { it.findActiveUserBySessionId(sessionId) }
    if (user == null) {
        respond(HttpStatusCode.Unauthorized)
        return null
    }
    return user
}

private fun allowedOrigins(): Set<String> = buildSet {
    add("https://$WEBAUTHN_RP_ID")
    for (app in ANDROID_APPS) {
        for (fp in app.sha256CertFingerprints) {
            val hex = fp.replace(":", "")
            if (hex.length == 64) {
                val b64 = encodeBase64Url(hex.hexToByteArray())
                add("android:apk-key-hash:$b64")
            }
        }
    }
}
