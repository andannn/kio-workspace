package kio.chat.page

import kio.auth.sdk.AuthConfig
import kio.chat.components.roomAsideMenu
import kio.http.CallContext
import kio.http.respondHtml
import kio.chat.util.*
import kio.shared.*
import kotlinx.html.*

fun TagConsumer<*>.chatHead(title: String) {
    head {
        meta(charset = "utf-8")
        meta(name = "viewport", content = "width=device-width, initial-scale=1")
        script(src = Config.HTMX_MIN_JS) { }
        script(src = Config.HTMX_WS_JS) { }
        script(src = Config.APP_JS) { attributes["defer"] = "defer" }
        script(src = Config.VOICE_JS) { attributes["defer"] = "defer" }
        script(src = Config.WEBRTC_JS) { attributes["defer"] = "defer" }
        link(rel = "stylesheet", href = "/static/shared/base.css")
        link(rel = "stylesheet", href = Config.APP_CSS)
        title { +title }
    }
}

context(authConfig: AuthConfig)
suspend fun CallContext.chatMainPage(roomId: Long? = null) {
    respondHtml {
        chatHead("Kio Chat")
        body(classes = "app chat-body") {
            aside(classes = "sidebar") {
                id = "sidebar"
                attributes["hx-ext"] = "ws"
                attributes["ws-connect"] = "/events"
                roomAsideMenu(roomId, logoutUrl = "${authConfig.authBaseUrl.trimEnd('/')}/logout")
            }
            main(classes = "chat-layout") {
                id = "room-content"
                if (roomId == null) {
                    div(classes = "chat-empty") { +"请选择左侧聊天室" }
                } else {
                    div {
                        hxGet = "/rooms/$roomId/content"
                        hxTrigger = "load"
                        hxTarget = "#room-content"
                        hxSwap = "innerHTML"
                    }
                }
            }
        }
    }
}
