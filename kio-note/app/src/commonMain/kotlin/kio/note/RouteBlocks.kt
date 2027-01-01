package kio.note

import io.ktor.http.HttpStatusCode
import kio.async.AsyncRawSource
import kio.auth.sdk.requireAuthUser
import kio.http.CallContext
import kio.http.CallInterceptor
import kio.http.Route
import kio.http.delete
import kio.http.post
import kio.http.receiveFormParameters
import kio.http.receiveMultipart
import kio.http.respond
import kio.http.respondHtml
import kio.http.route
import kio.logger.currentLogger
import kio.logger.info
import kio.note.components.noteBlock
import kio.note.domain.BlockType
import kio.note.domain.Repository
import kio.note.util.parseMarkdownBlocks
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.withContext
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext

context(_: Repository)
fun Route.noteBlockOperations() {
    route("{blockId}") {
        inject(BlockId()) {
            delete { call -> call.handleDeleteBlock() }
            post("text") { call -> call.handleChangeTextBlock() }
            post("upload-image") { call -> call.handleUploadImageBlock() }
            post("paste-image") { call -> call.handlePasteImageToTextBlock() }
            post("after") { call -> call.handleAddBlockAfter() }
            post("import-markdown") { call -> call.handleImportMarkdownAfter() }
            post("change-type") { call -> call.handleChangeBlockType() }
            post("checkbox") { call -> call.handleChangeCheckBox() }
            post("indent") { call -> call.handleChangeBlockIndent() }
        }
    }
}

private fun BlockId() = CallInterceptor { call, proceed ->
    val noteBlockId = call.requestParameters["blockId"]?.toLongOrNull()
    if (noteBlockId == null) {
        call.respond(
            HttpStatusCode.BadRequest,
            message = "request blockId parameter but get ${call.requestParameters["blockId"]}"
        )
    } else {
        withContext(CoroutineBlockId(noteBlockId)) {
            proceed(call)
        }
    }
}

private suspend fun requireBlockId(): Long {
    return currentCoroutineContext()[CoroutineBlockId]?.blockId ?: error("no block id")
}

private data class CoroutineBlockId(
    val blockId: Long
) : AbstractCoroutineContextElement(CoroutineBlockId) {
    companion object Key : CoroutineContext.Key<CoroutineBlockId>

    override fun toString(): String = "CoroutineBlockId(${blockId})"
}

context(repo: Repository)
private suspend fun CallContext.handleDeleteBlock() {
    val noteId = requireNoteId()
    val noteBlockId = requireBlockId()

    repo.deleteBlock(userId = requireAuthUser().userId, noteId, noteBlockId)
    respond(HttpStatusCode.OK)
}

context(repo: Repository)
private suspend fun CallContext.handleChangeTextBlock() {
    val noteId = requireNoteId()
    val noteBlockId = requireBlockId()

    val content = receiveFormParameters()["text"]
    if (content == null) {
        respond(HttpStatusCode.BadRequest)
        return
    }

    repo.saveTextToTextBlock(userId = requireAuthUser().userId, noteId, noteBlockId, content)
    respond(HttpStatusCode.OK)
}

context(repo: Repository)
private suspend fun CallContext.handleUploadImageBlock() {
    val noteId = requireNoteId()
    val noteBlockId = requireBlockId()

    val reader = receiveMultipart()
    var imageFileSource: AsyncRawSource? = null
    while (true) {
        val part = reader.nextPart() ?: break
        if (part.contentDisposition?.name == "image") {
            imageFileSource = part.body
            break
        }
    }

    if (imageFileSource == null) {
        respond(HttpStatusCode.BadRequest)
        return
    }
    val image = repo.saveImageToImageBlock(userId = requireAuthUser().userId, noteId, noteBlockId, imageFileSource)

    if (image == null) {
        respond(HttpStatusCode.BadRequest)
        return
    }

    respondHtml {
        noteBlock(noteId, image, autoFocus = true)
    }
}

context(repo: Repository)
private suspend fun CallContext.handlePasteImageToTextBlock() {
    val noteId = requireNoteId()
    val noteBlockId = requireBlockId()

    val reader = receiveMultipart()
    var imageFileSource: AsyncRawSource? = null
    while (true) {
        val part = reader.nextPart() ?: break
        if (part.contentDisposition?.name == "image") {
            imageFileSource = part.body
            break
        }
    }

    if (imageFileSource == null) {
        respond(HttpStatusCode.BadRequest, "no image file source.")
        return
    }

    val image = repo.saveImageAndChangeBlockTypeToImage(userId = requireAuthUser().userId, noteId, noteBlockId, imageFileSource)

    if (image == null) {
        respond(HttpStatusCode.BadRequest, "image save failed")
        return
    }

    respondHtml {
        noteBlock(noteId, image, autoFocus = true)
    }
}


context(repo: Repository)
private suspend fun CallContext.handleAddBlockAfter() {
    val type = requestParameters["type"]
    val noteId = requireNoteId()
    val noteBlockId = requireBlockId()
    currentLogger().info("Trying to add block after noteBlockId=$noteBlockId for note=$noteId.")
    if (type == null) {
        respond(HttpStatusCode.BadRequest)
        return
    }

    val blockType = BlockType.parse(type)
    if (blockType == null) {
        respond(HttpStatusCode.BadRequest)
        return
    }

    val indent = requestParameters["indent"]?.toIntOrNull()?.coerceIn(0, 6) ?: 0
    val newBlock = repo.addBlockAfter(userId = requireAuthUser().userId, noteId, noteBlockId, blockType, indent)
    if (newBlock == null) {
        respond(HttpStatusCode.NotFound)
        return
    }

    respondHtml {
        noteBlock(noteId, newBlock, autoFocus = true)
    }
}

context(repo: Repository)
private suspend fun CallContext.handleImportMarkdownAfter() {
    val noteId = requireNoteId()
    val noteBlockId = requireBlockId()
    val markdown = receiveFormParameters()["markdown"]
    if (markdown == null) {
        respond(HttpStatusCode.BadRequest)
        return
    }

    val parsedBlocks = parseMarkdownBlocks(markdown)
    if (parsedBlocks.isEmpty()) {
        respond(HttpStatusCode.NoContent)
        return
    }

    val newBlocks = repo.addBlocksAfter(
        userId = requireAuthUser().userId,
        noteId = noteId,
        blockId = noteBlockId,
        blocks = parsedBlocks,
    )
    if (newBlocks == null) {
        respond(HttpStatusCode.NotFound)
        return
    }

    respondHtml {
        newBlocks.forEach { block ->
            noteBlock(noteId, block)
        }
    }
}

context(repo: Repository)
private suspend fun CallContext.handleChangeCheckBox() {
    val noteId = requireNoteId()
    val noteBlockId = requireBlockId()
    val checked = receiveFormParameters()["check"].toBoolean()
    val block = repo.saveCheckedToTaskListItemBlock(userId = requireAuthUser().userId, noteId, noteBlockId, checked)
    if (block == null) {
        respond(HttpStatusCode.NotFound)
        return
    }
    respondHtml {
        noteBlock(noteId, block)
    }
}

context(repo: Repository)
private suspend fun CallContext.handleChangeBlockIndent() {
    val noteId = requireNoteId()
    val noteBlockId = requireBlockId()
    val indent = receiveFormParameters()["indent"]?.toIntOrNull()?.coerceIn(0, 6)
    if (indent == null) {
        respond(HttpStatusCode.BadRequest, "invalid indent")
        return
    }

    val block = repo.saveIndentToBlock(userId = requireAuthUser().userId, noteId, noteBlockId, indent)
    if (block == null) {
        respond(HttpStatusCode.NotFound)
        return
    }
    respond(HttpStatusCode.OK)
}

context(repo: Repository)
private suspend fun CallContext.handleChangeBlockType() {
    val typeParam = requestParameters["type"]
    val textContent = receiveFormParameters()["text"]
    val noteId = requireNoteId()
    val noteBlockId = requireBlockId()

    val blockType = typeParam?.let(BlockType::parse)
    if (blockType == null) {
        respond(HttpStatusCode.BadRequest, "block type invalid. $typeParam")
        return
    }

    currentLogger().info("trying to change block type for noteId=$noteId, noteBlock=$noteBlockId, type=$blockType")

    val content = when (blockType) {
        BlockType.HR, BlockType.IMAGE, BlockType.TABLE -> ""
        else -> textContent ?: ""
    }
    respondUpdatedBlock(noteId, noteBlockId, blockType, content, null)
}

context(repo: Repository)
private suspend fun CallContext.respondUpdatedBlock(
    noteId: Long,
    noteBlockId: Long,
    blockType: BlockType,
    content: String,
    extra: Any?
) {
    val block = repo.updateNoteBlock(userId = requireAuthUser().userId, noteId, noteBlockId, blockType, content, extra)
    if (block == null) {
        respond(HttpStatusCode.NotFound)
        return
    }

    respondHtml {
        noteBlock(noteId, block, autoFocus = true)
    }
}
