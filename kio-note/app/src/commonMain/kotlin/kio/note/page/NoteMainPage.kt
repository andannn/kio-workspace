package kio.note.page

import kio.auth.sdk.AuthClient
import kio.auth.sdk.AuthConfig
import kio.auth.sdk.requireAuthUser
import kio.http.CallContext
import kio.http.respondHtml
import kio.logger.currentLogger
import kio.logger.info
import kio.note.components.noteAsideMenu
import kio.note.components.noteContent
import kio.note.components.noteMainContentEmpty
import kio.note.components.noteSlashCommandMenu
import kio.note.util.Config
import kio.shared.hxGet
import kio.shared.hxPushUrl
import kio.shared.hxSwap
import kio.shared.hxTarget
import kio.shared.hxTrigger
import kio.shared.kioHead
import kio.shared.sidebarToggle
import kotlinx.coroutines.delay
import kotlinx.html.*
import kotlinx.html.head
import kotlinx.html.link
import kotlinx.html.script
import kotlinx.html.title
import kotlin.math.sign
import kotlin.time.Duration.Companion.seconds

fun TagConsumer<*>.kNoteHead(title: String) {
    kioHead(
        title = title,
        stylesheets = listOf(Config.APP_CSS, Config.HIGHLIGHT_CSS),
        scripts = listOf(Config.HTMX_MIN_JS, Config.HIGHLIGHT_JS),
        deferScripts = listOf(Config.APP_JS),
    )
}

context(authConfig: AuthConfig, authClient: AuthClient)
suspend fun CallContext.noteMainPage(noteId: Long? = null) {
    val authUser = requireAuthUser()
    val profile = authClient.getUserProfile(authUser.userId)
    currentLogger().info("respond Main Page: noteId=$noteId")
    respondHtml {
        kNoteHead("Knote")

        body(classes = "app") {
            sidebarToggle()
            aside (classes = "sidebar") {
                noteAsideMenu(
                    noteId,
                    accountUrl = "${authConfig.authBaseUrl.trimEnd('/')}/account",
                    logoutUrl = "${authConfig.authBaseUrl.trimEnd('/')}/logout",
                    nickname = profile?.nickname.orEmpty(),
                    username = profile?.username,
                    userId = authUser.userId,
                    avatarUrl = profile?.avatarUrl(authConfig.authBaseUrl),
                )
            }

            main(classes = "note-editor") {
                id = "note-content"

                if (noteId == null) {
                    noteMainContentEmpty()
                } else {
                    div {
                        hxGet = "/notes/${noteId}/editor"
                        hxTarget = "#note-content"
                        hxTrigger = "load"
                        hxSwap = "innerHTML"
                    }
                }
            }

            noteSlashCommandMenu()
        }
    }
}
