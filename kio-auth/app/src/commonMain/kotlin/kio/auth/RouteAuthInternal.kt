package kio.auth

import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.Parameters
import io.ktor.http.formUrlEncode
import kio.http.Route
import kio.http.get
import kio.http.respond
import kio.http.respondText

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

        val body = Parameters.build {
            append("userId", user.userId.toString())
            append("username", user.username)
            append("nickname", user.nickname)
        }.formUrlEncode()

        call.respondText(
            text = body,
            contentType = ContentType.Application.FormUrlEncoded,
            status = HttpStatusCode.OK,
        )
    }
}
