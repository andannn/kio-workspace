package kio.chat.util

import kio.shared.DbEnv

object Config {
    const val UPLOAD_DIR = "./data/uploads/"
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