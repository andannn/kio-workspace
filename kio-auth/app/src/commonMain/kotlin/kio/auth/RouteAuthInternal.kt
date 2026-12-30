package kio.auth

import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import kio.http.Route
import kio.http.get
import kio.http.respond
import kio.http.respondText
import kotlinx.serialization.json.Json

context(repo: AuthRepository)
fun Route.authInternalRoutes() {
    get("/internal/session") { call ->
        val sessionId = call.requestParameters["id"]
        if (sessionId.isNullOrBlank()) {
            call.respond(HttpStatusCode.Unauthorized)
            return@get
        }

        val user = repo.findActiveUserBySessionId(sessionId)
        if (user == null) {
            call.respond(HttpStatusCode.Unauthorized)
            return@get
        }

        call.respondText(
            text = Json.encodeToString(user),
            contentType = ContentType.Application.Json,
            status = HttpStatusCode.OK,
        )
    }
}
