package kio.chat.util

import kio.chat.domain.AppVersion
import kio.chat.domain.AppBuildVersion
import kio.shared.DbEnv

object Config {
    val APK_DOWNLOAD_DIRECTORY: String
        get() = kio.async.io.getEnv("APK_DOWNLOAD_DIRECTORY") ?: "/opt/kchat/downloads"

    const val UPLOAD_DIR = "./data/uploads/"
    const val ANDROID_APK_URL = "/downloads/kio-chat.apk"
    val ANDROID_APP_VERSION = AppVersion(
        versionCode = AppBuildVersion.VERSION_CODE,
        versionName = AppBuildVersion.VERSION_NAME,
    )
    const val APP_CSS = "/static/app/app.css"
    const val APP_JS = "/static/app/app.js"
    const val VOICE_JS = "/static/app/voice.js"
    const val WEBRTC_JS = "/static/app/webrtc.js"
    const val HTMX_WS_JS = "/static/dependencies/htmx-ws/ws.min.js"
    const val HTMX_MIN_JS = "/static/dependencies/htmx-core/htmx.min.js"
}

class Env(
    val db: DbEnv,
    val tlsCert: String,
    val tlsKey: String,
)