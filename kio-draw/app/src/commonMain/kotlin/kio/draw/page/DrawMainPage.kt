package kio.draw.page

import kio.auth.sdk.AuthConfig
import kio.draw.components.drawAsideMenu
import kio.draw.components.drawingEditor
import kio.draw.components.drawingWorkspaceEmpty
import kio.draw.database.DrawingRepository
import kio.auth.sdk.requireAuthUser
import kio.http.CallContext
import kio.http.respondHtml
import kio.shared.kioHead
import kotlinx.html.*

private const val APP_CSS = "/static/app/app.css"
private const val DRAW_JS = "/static/app/draw.js"
private const val HTMX_MIN_JS = "/static/dependencies/htmx-core/htmx.min.js"

fun TagConsumer<*>.kDrawHead(title: String) {
    kioHead(
        title = title,
        stylesheets = listOf(APP_CSS),
        scripts = listOf(HTMX_MIN_JS),
        deferScripts = listOf(DRAW_JS),
    )
}

context(repo: DrawingRepository, authConfig: AuthConfig)
suspend fun CallContext.drawMainPage(selectedDrawingId: Long? = null) {
    val user = requireAuthUser()
    val drawings = repo.listDrawings(user.userId)
    val selectedDrawing = selectedDrawingId?.let { repo.getDrawing(user.userId, it) }

    respondHtml {
        kDrawHead(selectedDrawing?.title ?: "Kdraw")

        body(classes = "app") {
            aside(classes = "sidebar") {
                drawAsideMenu(
                    drawings = drawings,
                    selectedDrawingId = selectedDrawing?.id,
                    logoutUrl = "${authConfig.authBaseUrl.trimEnd('/')}/logout",
                )
            }

            main(classes = "draw-workspace") {
                id = "draw-workspace"
                if (selectedDrawing == null) {
                    drawingWorkspaceEmpty()
                } else {
                    drawingEditor(selectedDrawing)
                }
            }
        }
    }
}
