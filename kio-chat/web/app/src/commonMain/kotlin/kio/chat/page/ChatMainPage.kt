package kio.chat.page

import kio.auth.sdk.AuthClient
import kio.auth.sdk.AuthConfig
import kio.auth.sdk.requireAuthUser
import kio.chat.components.roomAsideMenu
import kio.http.CallContext
import kio.http.respondHtml
import kio.chat.util.*
import kio.shared.*
import kotlinx.html.*

fun TagConsumer<*>.chatHead(title: String) {
    kioHead(
        title = title,
        stylesheets = listOf(Config.APP_CSS),
        scripts = listOf(Config.HTMX_MIN_JS, Config.HTMX_WS_JS),
        deferScripts = listOf(Config.APP_JS, Config.VOICE_JS, Config.WEBRTC_JS),
    )
}

context(authConfig: AuthConfig, authClient: AuthClient)
suspend fun CallContext.chatMainPage(roomId: Long? = null) {
    val authUser = requireAuthUser()
    val profile = authClient.getUserProfile(authUser.userId)
    respondHtml {
        chatHead("Kio Chat")
        body(classes = "app chat-body") {
            sidebarToggle()
            aside(classes = "sidebar") {
                id = "sidebar"
                attributes["hx-ext"] = "ws"
                attributes["ws-connect"] = "/events"
                roomAsideMenu(
                    roomId,
                    accountUrl = "${authConfig.authBaseUrl.trimEnd('/')}/account",
                    logoutUrl = "${authConfig.authBaseUrl.trimEnd('/')}/logout",
                    nickname = profile?.nickname.orEmpty(),
                    username = profile?.username,
                    userId = authUser.userId,
                    avatarUrl = profile?.avatarUrl(authConfig.authBaseUrl),
                )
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
