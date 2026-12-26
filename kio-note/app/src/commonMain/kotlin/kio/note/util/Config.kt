package kio.note.util

import kio.shared.DbEnv

object Config {
    const val APP_CSS = "/static/app/app.css"
    const val APP_JS = "/static/app/app.js"
    const val HIGHLIGHT_CSS = "/static/dependencies/highlight/github-dark.min.css"
    const val HIGHLIGHT_JS = "/static/dependencies/highlight/highlight.min.js"
    const val HTMX_MIN_JS = "/static/dependencies/htmx-core/htmx.min.js"
}

class Env(
    val db: DbEnv,
    val tlsCert: String,
    val tlsKey: String,
)
