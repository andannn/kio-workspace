package kio.draw

import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import kio.auth.sdk.AuthConfig
import kio.auth.sdk.requireAuthUser
import kio.draw.components.drawingEditor
import kio.draw.components.drawingList
import kio.draw.components.drawingListItem
import kio.draw.components.drawingWorkspaceEmpty
import kio.draw.database.DrawingRepository
import kio.draw.page.drawMainPage
import kio.http.*
import kio.shared.hxSwapOob
import kio.shared.json
import kotlinx.html.div
import kotlinx.html.id
import kotlinx.serialization.Serializable

@Serializable
data class SaveDrawingResponse(
    val id: Long,
    val title: String,
)

context(repo: DrawingRepository, authConfig: AuthConfig)
fun Route.drawingsRoute() {
    route("/drawings") {
        get { call -> call.handleListDrawings() }
        post { call -> call.handleCreateDrawing() }

        route("/{id}") {
            get { call -> call.handleGetDrawing() }
            put { call -> call.handleSaveDrawing() }
            delete { call -> call.handleDeleteDrawing() }
        }
    }
}

context(repo: DrawingRepository)
private suspend fun CallContext.handleListDrawings() {
    val user = requireAuthUser()
    val drawings = repo.listDrawings(user.userId)
    val selectedId = requestParameters["selectedId"]?.toLongOrNull()
    respondHtml {
        drawingList(drawings, selectedId)
    }
}

context(repo: DrawingRepository)
private suspend fun CallContext.handleCreateDrawing() {
    val user = requireAuthUser()
    val created = repo.createDrawing(user.userId)
    respondHtml {
        drawingListItem(
            id = created.id,
            title = created.title,
            selected = true,
        )
        div {
            id = "draw-workspace"
            hxSwapOob = "innerHTML"
            drawingEditor(created)
        }
    }
}

context(repo: DrawingRepository, authConfig: AuthConfig)
private suspend fun CallContext.handleGetDrawing() {
    val id = requestParameters["id"]?.toLongOrNull()
    if (id == null) {
        respond(HttpStatusCode.BadRequest, "Invalid drawing id")
        return
    }
    val user = requireAuthUser()
    val drawing = repo.getDrawing(user.userId, id)
    if (drawing == null) {
        respond(HttpStatusCode.NotFound, "Drawing not found")
        return
    }

    if (requestHeaders["HX-Request"] == "true") {
        respondHtml {
            drawingEditor(drawing)
        }
    } else {
        drawMainPage(selectedDrawingId = drawing.id)
    }
}

context(repo: DrawingRepository)
private suspend fun CallContext.handleSaveDrawing() {
    val id = requestParameters["id"]?.toLongOrNull()
    if (id == null) {
        respond(HttpStatusCode.BadRequest, "Invalid drawing id")
        return
    }
    val user = requireAuthUser()
    val params = receiveFormParameters()
    val canvasData = params["canvasData"] ?: ""
    val normalizedTitle = params["title"]?.trim().orEmpty().ifEmpty { "Untitled" }
    val updated = repo.saveDrawing(
        userId = user.userId,
        id = id,
        title = normalizedTitle,
        canvasData = canvasData,
    )
    if (updated == null) {
        respond(HttpStatusCode.NotFound, "Drawing not found")
        return
    }
    respondText(
        text = json(SaveDrawingResponse(id = updated.id, title = updated.title)),
        contentType = ContentType.Application.Json,
        status = HttpStatusCode.OK,
    )
}

context(repo: DrawingRepository)
private suspend fun CallContext.handleDeleteDrawing() {
    val drawingId = requestParameters["id"]?.toLongOrNull()
    if (drawingId == null) {
        respond(HttpStatusCode.BadRequest, "Invalid drawing id")
        return
    }
    val user = requireAuthUser()
    repo.deleteDrawing(user.userId, drawingId)
    val activeId = requestParameters["activeId"]?.toLongOrNull()
    respondHtml {
        if (activeId == drawingId) {
            div {
                id = "draw-workspace"
                hxSwapOob = "innerHTML"
                drawingWorkspaceEmpty()
            }
        }
    }
}
