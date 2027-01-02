package kio.note

import kio.auth.sdk.AuthClient
import kio.auth.sdk.AuthConfig
import kio.auth.sdk.AuthSession
import kio.auth.sdk.requireAuthUser
import kio.http.*
import kio.note.components.noteContent
import kio.note.components.noteItem
import kio.note.components.noteList
import kio.note.components.trashNoteList
import kio.note.domain.BlockType
import kio.note.domain.Repository
import kio.shared.hxSwapOob
import kotlinx.html.div
import kotlinx.html.id

context(_: Repository, _: AuthConfig, _: AuthClient)
fun Route.notesRoute() {
    route("/notes") {
        post { call -> call.handleNewNote() }

        route("recent") {
            get { call -> call.handleGetNoteList() }
        }

        route("trash") {
            get { call -> call.handleGetTrashNotes() }
        }

        notesFolders()

        route("/notes") {
            noteRoute()
        }
    }
}


context(repo: Repository)
private suspend fun CallContext.handleGetTrashNotes() {
    val notes = repo.getTrashNotes(requireAuthUser().userId)
    respondHtml {
        trashNoteList(notes)
    }
}

context(repo: Repository)
private suspend fun CallContext.handleGetNoteList() {
    val notes = repo.getAllNoteMetaData(requireAuthUser().userId)
    val selectedNoteId = requestParameters["selectedNoteId"]
    respondHtml {
        noteList(notes, selectedNoteId)
    }
}

context(repo: Repository)
private suspend fun CallContext.handleNewNote() {
    val note = repo.createNewNoteForUser(requireAuthUser().userId)
    val noteBlock = repo.addBlockAfter(userId = requireAuthUser().userId, noteId = note.id, blockId = null, type = BlockType.TEXT)!!
    val newNote = note.copy(blocks = mutableListOf(noteBlock))
    respondHtml(
        configHeaders = {
            append("HX-Push-Url", "/notes/${newNote.id}")
        }
    ) {
        noteItem(newNote, true)

        div {
            this.id = "note-content"
            hxSwapOob = "innerHTML"

            noteContent(newNote, focusTitle = true)
        }
    }
}
