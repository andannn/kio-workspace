package kio.note.util

import kio.note.shared.DbEnv

object Config {
    const val APP_CSS = "/static/app/app.css"
    const val APP_JS = "/static/app/app.js"
    const val HIGHLIGHT_CSS = "/static/highlight/github-dark.min.css"
    const val HIGHLIGHT_JS = "/static/highlight/highlight.min.js"
    const val HTMX_MIN_JS = "/static/htmx/htmx.min.js"
}

class Env(
    val db: DbEnv,
    val tlsCert: String,
    val tlsKey: String,
)
