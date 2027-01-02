package kio.note.page

import kio.auth.sdk.AuthClient
import kio.auth.sdk.AuthConfig
import kio.auth.sdk.requireAuthUser
import kio.http.CallContext
import kio.http.respondHtml
import kio.logger.currentLogger
import kio.logger.info
import kio.note.components.noteAsideMenu
import kio.note.components.noteMainContentEmpty
import kio.note.components.noteSlashCommandMenu
import kio.note.util.Config
import kio.shared.*
import kotlinx.html.*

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
