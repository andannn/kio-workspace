package kio.note

import io.ktor.http.HttpStatusCode
import kio.auth.sdk.AuthClient
import kio.auth.sdk.AuthConfig
import kio.auth.sdk.OptionalAuthSession
import kio.auth.sdk.optionalAuthUser
import kio.auth.sdk.requireAuthUser
import kio.auth.sdk.respondUnauthorizedRedirect
import kio.compression.writeZip
import kio.http.CallContext
import kio.http.CallInterceptor
import kio.http.Route
import kio.http.delete
import kio.http.get
import kio.http.patch
import kio.http.post
import kio.http.receiveFormParameters
import kio.http.respond
import kio.http.respondHtml
import kio.http.respondWithSink
import kio.http.route
import kio.note.components.moveTargetFolderList
import kio.note.components.noteContent
import kio.note.components.noteFolders
import kio.note.components.noteItem
import kio.note.components.noteList
import kio.note.components.noteMainContentEmpty
import kio.note.components.noteShareBar
import kio.note.components.trashNoteList
import kio.note.domain.Repository
import kio.note.page.noteMainPage
import kio.note.page.sharedNotePage
import kio.note.util.writeMarkdownFolder
import kio.shared.hxSwapOob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.withContext
import kotlinx.html.div
import kotlinx.html.id
import kotlinx.html.title
import kotlinx.html.ul
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext

context(repo: Repository, authConfig: AuthConfig, authClient: AuthClient)
fun Route.notePageRoute() {
    route("/notes/{id}") {
        inject(OptionalAuthSession(authConfig, authClient), NoteId(), NoteAccess()) {
            get { call ->
                when (requireNoteAccess()) {
                    NoteAccessLevel.Owner -> call.noteMainPage(noteId = requireNoteId())
                    NoteAccessLevel.PublicReadOnly -> {
                        val note = repo.getNoteById(requireNoteId())
                        if (note == null) {
                            call.respond(HttpStatusCode.NotFound)
                        } else {
                            call.sharedNotePage(note)
                        }
                    }
                }
            }
        }
    }
}

context(_: Repository, _: AuthConfig, _: AuthClient)
fun Route.noteRoute() {
    route("/{id}") {
        inject(NoteId(), NoteOwner()) {
            delete { call -> call.handleDeleteNote() }
            post("restore") { call -> call.handleRestoreNote() }

            post("change_folder") { call -> call.handleChangeFolder() }
            get("target_folder_list") { call -> call.handleGetMoveTargetFolders() }
            get("export") { call -> call.handleExportNote() }
            get("editor") { call -> call.handleGetNoteEditor() }
            patch("title") { call -> call.handleChangeTitle() }
            post("share") { call -> call.handleToggleShare() }

            noteBlocks()
        }
    }
}

sealed interface NoteAccessLevel {
    data object Owner : NoteAccessLevel
    data object PublicReadOnly : NoteAccessLevel
}

suspend fun requireNoteAccess(): NoteAccessLevel {
    return currentCoroutineContext()[CoroutineNoteAccess]?.access ?: error("no NoteAccess")
}

context(repo: Repository, authConfig: AuthConfig)
fun NoteAccess() = CallInterceptor { call, proceed ->
    val noteId = requireNoteId()
    val user = optionalAuthUser()
    val access = when {
        user != null && repo.isNoteOwner(userId = user.userId, noteId = noteId) -> NoteAccessLevel.Owner
        repo.isNotePublic(noteId = noteId) -> NoteAccessLevel.PublicReadOnly
        else -> null
    }

    if (access != null) {
        withContext(CoroutineNoteAccess(access)) {
            proceed(call)
        }
    } else if (user == null) {
        call.respondUnauthorizedRedirect(authConfig)
    } else {
        call.respond(HttpStatusCode.Forbidden)
    }
}

private data class CoroutineNoteAccess(
    val access: NoteAccessLevel,
) : AbstractCoroutineContextElement(CoroutineNoteAccess) {
    companion object Key : CoroutineContext.Key<CoroutineNoteAccess>
}


suspend fun requireNoteId(): Long {
    return currentCoroutineContext()[CoroutineNoteId]?.noteId ?: error("no noteId")
}

private fun NoteId() = CallInterceptor { call, proceed ->
    val noteId = call.requestParameters["id"]?.toLongOrNull()
    if (noteId == null) {
        call.respond(
            HttpStatusCode.BadRequest,
            message = "request note id parameter but get ${call.requestParameters["id"]}"
        )
    } else {
        withContext(CoroutineNoteId(noteId)) {
            proceed(call)
        }
    }
}

context(repo: Repository)
private fun NoteOwner() = CallInterceptor { call, proceed ->
    val noteId = requireNoteId()
    val userId = requireAuthUser().userId
    if (!repo.isNoteOwner(userId = userId, noteId = noteId)) {
        call.respond(HttpStatusCode.Forbidden)
    } else {
        proceed(call)
    }
}

private data class CoroutineNoteId(
    val noteId: Long
) : AbstractCoroutineContextElement(CoroutineNoteId) {
    companion object Key : CoroutineContext.Key<CoroutineNoteId>

    override fun toString(): String = "CoroutineNoteId(${noteId})"
}

context(repo: Repository)
private suspend fun CallContext.handleChangeTitle() {
    val id = requireNoteId()

    val newTitle = receiveFormParameters()["title"]
    if (newTitle == null) {
        respond(HttpStatusCode.BadRequest)
        return
    }

    val note = repo.changeNoteTitleById(id, newTitle)
    if (note == null) {
        respond(HttpStatusCode.NotFound)
        return
    }

    respondHtml {
        div {
            this.id = "note-${note.id}"
            hxSwapOob = "innerHTML"

            noteItem(note)
        }
    }
}

context(repo: Repository)
private suspend fun CallContext.handleRestoreNote() {
    val userId = requireAuthUser().userId
    val noteId = requireNoteId()
    val restored = repo.restoreNoteById(noteId)
    if (restored == null) {
        respond(HttpStatusCode.NotFound)
        return
    }

    val recentNotes = repo.getAllNoteMetaData(userId)
    val folders = repo.getAllNoteFolder(userId)
    respondHtml {
        ul {
            id = "note-list-items"
            hxSwapOob = "innerHTML"

            noteList(recentNotes, selectedNoteId = null)
        }
        ul {
            id = "folder_items"
            hxSwapOob = "innerHTML"

            noteFolders(folders)
        }
    }
}

context(repo: Repository)
private suspend fun CallContext.handleDeleteNote() {
    val userId = requireAuthUser().userId
    val idToDelete = requireNoteId()
    val currentNoteId = requestParameters["currentNoteId"]?.toLongOrNull()

    repo.deleteNoteById(idToDelete)
    val trashNotes = repo.getTrashNotes(userId)

    respondHtml {
        ul {
            id = "trash-list-items"
            hxSwapOob = "innerHTML"

            trashNoteList(trashNotes)
        }

        if (currentNoteId == idToDelete) {
            div {
                id = "note-content"
                hxSwapOob = "innerHTML"

                noteMainContentEmpty()
            }
        }
    }
}

context(repo: Repository)
private suspend fun CallContext.handleGetNoteEditor() {
    val id = requireNoteId()
    val editable = requestParameters["editable"]?.toBooleanStrictOrNull() ?: false

    val note = repo.getNoteById(id)
    if (note == null) {
        respond(HttpStatusCode.NotFound)
        return
    }

    respondHtml {
        title { +"${note.title} - Knote" }
        noteContent(note, focusTitle = false, readOnly = !editable, showOwnerActions = true)
    }
}

context(repo: Repository)
private suspend fun CallContext.handleToggleShare() {
    val id = requireNoteId()
    val isPublicParam = requestParameters["isPublic"]?.toBooleanStrictOrNull()
    val targetPublic = isPublicParam ?: run {
        val current = repo.getNoteById(id) ?: run {
            respond(HttpStatusCode.NotFound)
            return
        }
        !current.isPublic
    }

    val updated = repo.setNotePublicShare(id, targetPublic)
    if (updated == null) {
        respond(HttpStatusCode.NotFound)
        return
    }

    respondHtml {
        noteShareBar(updated)
    }
}

context(repo: Repository)
private suspend fun CallContext.handleChangeFolder() {
    val folderId = requestParameters["folderId"]?.toLongOrNull()
    val note = repo.changeNoteFolder(requireNoteId(), folderId)
    if (note == null) {
        respond(HttpStatusCode.NotFound)
        return
    }

    val userId = requireAuthUser().userId
    val folders = repo.getAllNoteFolder(userId)
    respondHtml {
        ul {
            id = "folder_items"
            hxSwapOob = "innerHTML"
            noteFolders(folders, expandedFolderId = folderId)
        }
    }
}

context(repo: Repository)
private suspend fun CallContext.handleGetMoveTargetFolders() {
    val noteId = requireNoteId()
    val userId = requireAuthUser().userId
    val note = repo.getNoteById(noteId)
    if (note == null) {
        respond(HttpStatusCode.NotFound)
        return
    }
    val noteFolder = repo.getNoteFolderByNoteId(noteId)
    val excludedFolderIds = noteFolder?.id?.let { listOf(it) } ?: emptyList()
    val folders = repo.getAllNoteFolder(requireAuthUser().userId, excludedFolderIds)
    respondHtml { moveTargetFolderList(noteId, folders) }
}


context(repo: Repository)
private suspend fun CallContext.handleExportNote() {
    val note = repo.getNoteById(requireNoteId())
    if (note == null) {
        respond(HttpStatusCode.NotFound)
        return
    }

    respondWithSink(
        HttpStatusCode.OK,
        configHeaders = {
            append("Content-Disposition", "attachment; filename=${note.title}.zip")
        }
    ) { sink ->
        sink.writeZip {
            writeMarkdownFolder(null, note, blocksGetter = { repo.getNoteBlocksFlow(it) })
        }
    }
}
