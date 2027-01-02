package kio.note.page

import kio.http.CallContext
import kio.http.respondHtml
import kio.note.components.noteContent
import kio.note.domain.Note
import kio.note.util.Config
import kio.shared.kioHead
import kotlinx.html.body
import kotlinx.html.id
import kotlinx.html.main
import kotlinx.html.script
import kotlinx.html.unsafe

suspend fun CallContext.sharedNotePage(note: Note) {
    respondHtml {
        kioHead(
            title = "${note.title} - Knote",
            stylesheets = listOf(Config.APP_CSS, Config.HIGHLIGHT_CSS),
            scripts = listOf(Config.HIGHLIGHT_JS),
        )

        body(classes = "app shared-note-page") {
            main(classes = "note-editor") {
                id = "note-content"
                noteContent(note, focusTitle = false, readOnly = true)
            }

            script {
                unsafe {
                    +"""
                    document.addEventListener("DOMContentLoaded", function () {
                        if (window.hljs) {
                            window.hljs.highlightAll();
                        }
                    });
                    function setClipboard(el) {
                        if (!el || !navigator.clipboard) return;
                        navigator.clipboard.writeText(el.textContent || "");
                    }
                    """.trimIndent()
                }
            }
        }
    }
}
