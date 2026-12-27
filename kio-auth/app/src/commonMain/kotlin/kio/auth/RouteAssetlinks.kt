package kio.auth

import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import kio.auth.internal.encodeBase64Url
import kio.http.CallContext
import kio.http.Route
import kio.http.get
import kio.http.respondText
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

internal const val CHALLENGE_BYTES = 32
internal const val WEBAUTHN_RP_ID = "kauth.andannn.duckdns.org"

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

internal val passkeyOptionsJson = Json { encodeDefaults = true }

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

fun Route.assetlinksRoutes() {
    get("/.well-known/assetlinks.json") { call ->
        call.handleAssetLinks()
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

internal fun allowedOrigins(): Set<String> = buildSet {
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
