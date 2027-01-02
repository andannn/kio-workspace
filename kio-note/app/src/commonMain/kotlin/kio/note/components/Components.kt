package kio.note.components

import kio.note.domain.Note
import kio.note.domain.NoteBlock
import kio.note.domain.NoteFolder
import kio.shared.dropdownMenu
import kio.shared.hxDelete
import kio.shared.hxGet
import kio.shared.hxInclude
import kio.shared.hxIndicator
import kio.shared.hxPatch
import kio.shared.hxPost
import kio.shared.hxPushUrl
import kio.shared.hxSwap
import kio.shared.hxTarget
import kio.shared.hxTrigger
import kio.shared.hxVals
import kio.shared.sidebarAccountMenu
import kio.shared.sideInlineEditorInput
import kio.shared.sideItemMenu
import kio.shared.sideMenuItem
import kio.shared.sideMenuLink
import kio.shared.sidebarHeader
import kio.shared.sidebarIconButton
import kotlinx.html.*

private data class SlashCommandItem(
    val id: String,
    val label: String,
    val hint: String = "/$id",
    val keywords: List<String> = emptyList(),
    val danger: Boolean = false,
)

private val noteBlockSlashCommands = listOf(
    SlashCommandItem("text", "正文", "/text", listOf("text", "p", "paragraph", "zw")),
    SlashCommandItem("h1", "一级标题", "/h1", listOf("h1", "heading1", "title")),
    SlashCommandItem("h2", "二级标题", "/h2", listOf("h2", "heading2")),
    SlashCommandItem("h3", "三级标题", "/h3", listOf("h3", "heading3")),
    SlashCommandItem("h4", "四级标题", "/h4", listOf("h4", "heading4")),
    SlashCommandItem("h5", "五级标题", "/h5", listOf("h5", "heading5")),
    SlashCommandItem("h6", "六级标题", "/h6", listOf("h6", "heading6")),
    SlashCommandItem("task_list_item", "待办事项", "/todo", listOf("todo", "task", "checkbox", "db")),
    SlashCommandItem("bullet_list_item", "无序列表", "/ul", listOf("ul", "bullet", "list")),
    SlashCommandItem("ordered_list_item", "有序列表", "/ol", listOf("ol", "ordered", "number", "list")),
    SlashCommandItem("code", "代码块", "/code", listOf("code", "pre", "snippet")),
    SlashCommandItem("quote", "引用", "/quote", listOf("quote", "blockquote")),
    SlashCommandItem("hr", "分割线", "/hr", listOf("hr", "divider", "line")),
    SlashCommandItem("table", "表格", "/table", listOf("table", "grid")),
    SlashCommandItem("image", "图片", "/img", listOf("img", "image", "pic", "photo")),
    SlashCommandItem("import_file", "从文件导入 Markdown", "/file", listOf("import", "file", "markdown", "md")),
    SlashCommandItem("import_clipboard", "从剪贴板导入 Markdown", "/paste", listOf("import", "clipboard", "paste", "markdown", "md")),
    SlashCommandItem("delete", "删除", "/del", listOf("del", "delete", "remove"), danger = true),
)

fun FlowContent.noteSlashCommandMenu(
    id: String = "slash-command-menu",
    emptyText: String = "无匹配指令",
) {
    div(classes = "slash-command-menu") {
        this.id = id
        attributes["popover"] = "manual"
        attributes["role"] = "listbox"

        noteBlockSlashCommands.forEach { item ->
            val classes = if (item.danger) {
                "slash-command-item slash-command-item-danger"
            } else {
                "slash-command-item"
            }
            button(classes = classes, type = ButtonType.button) {
                attributes["role"] = "option"
                attributes["aria-selected"] = "false"
                attributes["data-command-id"] = item.id
                attributes["data-label"] = item.label
                attributes["data-hint"] = item.hint
                attributes["data-keywords"] = item.keywords.joinToString(",")

                span(classes = "slash-command-label") { +item.label }
                span(classes = "slash-command-hint") { +item.hint }
            }
        }

        div(classes = "slash-command-empty") {
            attributes["hidden"] = "hidden"
            +emptyText
        }
    }
}

fun TagConsumer<*>.noteMainContentEmpty() {
    p(classes = "note-editor-empty") { +"请选择一篇笔记" }
}

fun TagConsumer<*>.noteAsideMenu(
    selectedNoteId: Long? = null,
    accountUrl: String,
    logoutUrl: String,
    nickname: String,
    username: String? = null,
    userId: Long? = null,
    avatarUrl: String? = null,
) {

    val noteListId = "note-list-items"

    sidebarHeader(title = "Knote") {
        sidebarIconButton(ariaLabel = "新建文件夹") {
            hxPost = "/notes/folders"
            hxTarget = "#folder_items"
            hxSwap = "afterbegin"
            attributes["hx-disabled-elt"] = "this"
            unsafe {
                raw("""<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M4 20h16a2 2 0 0 0 2-2V8a2 2 0 0 0-2-2h-7.93a2 2 0 0 1-1.66-.9l-.82-1.2A2 2 0 0 0 7.93 3H4a2 2 0 0 0-2 2v13c0 1.1.9 2 2 2Z"/><path d="M12 10v6"/><path d="M9 13h6"/></svg>""")
            }
        }
        sidebarIconButton(ariaLabel = "新建笔记") {
            hxPost = "/notes"
            hxTarget = "#$noteListId"
            hxSwap = "afterbegin"
            attributes["hx-disabled-elt"] = "this"
            attributes["hx-on:click"] =
                """
                document.querySelectorAll('.note-item.selected')
                    .forEach(it => it.classList.remove('selected'))
                """.trimIndent()
            unsafe {
                raw("""<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M12 3H5a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7"/><path d="M18.375 2.625a1 1 0 0 1 3 3l-9.013 9.014a2 2 0 0 1-.853.505l-2.873.84a.5.5 0 0 1-.62-.62l.84-2.873a2 2 0 0 1 .506-.852z"/></svg>""")
            }
        }
    }

    div(classes = "sidebar-content") {
        section(classes = "sidebar-folders") {
            hxGet = "/notes/folders"
            hxTrigger = "load"
            val nodeFolderId = "folder_items"
            hxTarget = "#$nodeFolderId"

            div(classes = "section-header") {
                h2(classes = "section-title") { +"文件夹" }
                folderSectionOptionsMenu()
            }

            ul {
                id = nodeFolderId
            }
        }

        section(classes = "sidebar-notes") {
            hxGet = "/notes/recent?selectedNoteId=${selectedNoteId?.toString().orEmpty()}"
            hxTrigger = "load"
            hxTarget = "#$noteListId"
            hxSwap = "innerHTML"

            h2(classes = "section-title") { +"最近" }
            ul {
                id = noteListId
            }
        }

        section(classes = "sidebar-notes sidebar-trash") {
            hxGet = "/notes/trash"
            hxTrigger = "load"
            val trashListId = "trash-list-items"
            hxTarget = "#$trashListId"
            hxSwap = "innerHTML"

            h2(classes = "section-title") { +"回收站" }
            ul {
                id = trashListId
            }
        }
    }

    div(classes = "sidebar-footer") {
        sidebarAccountMenu(
            nickname = nickname,
            username = username,
            userId = userId,
            avatarUrl = avatarUrl,
            accountUrl = accountUrl,
            logoutUrl = logoutUrl,
        )
    }
}

fun TagConsumer<*>.noteFolders(
    folders: List<NoteFolder>,
    expandedFolderId: Long? = null,
) {
    folders.forEach { folder ->
        folderItem(folder, expanded = folder.id == expandedFolderId)
    }
}

fun TagConsumer<*>.trashNoteList(notes: List<Note>) {
    if (notes.isEmpty()) {
        li(classes = "menu-empty") { +"暂无内容" }
        return
    }
    notes.forEach { note ->
        trashNoteItem(note)
    }
}

fun TagConsumer<*>.trashNoteItem(note: Note) {
    li(classes = "side-item note-item trash-note-item") {
        id = "trash-note-${note.id}"
        span(classes = "side-item-link note-item-open") {
            span(classes = "side-item-name") {
                +(note.title.ifEmpty { "无标题笔记" })
            }
        }
        button(classes = "trash-restore-btn", type = ButtonType.button) {
            hxPost = "/notes/${note.id}/restore"
            hxTarget = "closest .trash-note-item"
            hxSwap = "delete"
            +"恢复"
        }
    }
}

fun TagConsumer<*>.folderNameEditor(folder: NoteFolder) {
    li(classes = "note-folder side-item-editing note-folder-editing") {
        sideInlineEditorInput(
            commitUrl = "/notes/folders/${folder.id}/name-commit",
            value = folder.name,
            ariaLabel = "文件夹名称",
            hxTarget = "closest .note-folder",
            extraClasses = "note-folder-name-input",
        )
    }
}

fun TagConsumer<*>.folderItem(folder: NoteFolder, expanded: Boolean = false) {
    li(classes = "note-folder") {
        details(classes = "note-folder-details") {
            if (expanded) attributes["open"] = ""
            summary(classes = "note-folder-summary") {
                span(classes = "note-folder-name") { +folder.name }
            }

            ul(classes = "note-folder-notes") {
                if (folder.notes.isEmpty()) {
                    li(classes = "note-folder-empty") { +"暂无笔记" }
                } else {
                    folder.notes.forEach { note ->
                        noteItem(note = note, folder = folder)
                    }
                }
            }
        }
        folderItemOptionsMenu(folderId = folder.id)
    }
}

fun TagConsumer<*>.noteList(notes: List<Note>, selectedNoteId: String?) {
    notes.forEach { note ->
        noteItem(note, note.id.toString() == selectedNoteId)
    }
}

fun TagConsumer<*>.noteItem(
    note: Note,
    selected: Boolean = false,
    folder: NoteFolder? = null,
) {
    li(classes = "side-item note-item") {
        val noteId = "note-${note.id}"
        id = noteId

        if (selected) classes += setOf("selected")

        button(classes = "side-item-link note-item-open") {
            hxGet = "/notes/${note.id}/editor"
            hxTarget = "#note-content"
            hxSwap = "innerHTML"
            hxPushUrl = "/notes/${note.id}"
            attributes["hx-on:click"] =
                """
                document.querySelectorAll('.note-item.selected')
                    .forEach(it => it.classList.remove('selected'));
                this.closest('.note-item').classList.add('selected');
                """.trimIndent()
            span(classes = "side-item-name") { +note.title }
        }

        noteItemOptionsMenu(note.id, folder)
    }
}

fun TagConsumer<*>.noteContent(note: Note, focusTitle: Boolean = false) {
    article(classes = "note-document") {
        hiddenInput {
            id = "current-note-id"
            name = "currentNoteId"
            value = note.id.toString()
        }

        div(classes = "note-header") {
            textArea(classes = "note-title") {
                rows = "1"
                name = "title"
                hxPatch = "/notes/${note.id}/title"
                hxTrigger = "input changed delay:500ms"
                hxSwap = "none"
                attributes["onkeydown"] = "handleTitleKeyDown(event, this)"
                attributes["data-note-id"] = note.id.toString()
                this.autoFocus = focusTitle
                if (focusTitle) {
                    attributes["onfocus"] = "this.select(); this.removeAttribute('onfocus')"
                }
                +note.title
            }
        }

        div(classes = "note-blocks") {
            id = "note-blocks-${note.id}"

            note.blocks.forEach { block ->
                noteBlock(note.id, block, autoFocus = false)
            }
        }
    }
}

fun TagConsumer<*>.noteBlock(noteId: Long, block: NoteBlock, autoFocus: Boolean = false) {
    div(classes = "note-block") {
        val blockContainerId = "block-${block.blockId}"
        id = blockContainerId

        when (block) {
            is NoteBlock.Text -> {
                textNoteBlock(noteId, block, autoFocus)
            }

            is NoteBlock.Image -> {
                imageNoteBlock(blockContainerId, noteId, block, autoFocus)
            }

            is NoteBlock.TaskListItem -> {
                taskListItemBlock(noteId, block, autoFocus)
            }

            is NoteBlock.BulletListItem -> {
                bulletListItemBlock(noteId, block, autoFocus)
            }

            is NoteBlock.OrderedListItem -> {
                orderedListItemBlock(noteId, block, autoFocus)
            }

            is NoteBlock.Code -> {
                codeNoteBlock(noteId, block, autoFocus)
            }

            is NoteBlock.Hr -> {
                hrNoteBlock(noteId, block, autoFocus)
            }

            is NoteBlock.Table -> {
                tableNoteBlock(noteId, block, autoFocus)
            }
        }

        addBlockMenu(blockContainerId, noteId, block.blockId)
    }
}

private fun TagConsumer<*>.imageNoteBlock(
    blockContainerId: String,
    noteId: Long,
    block: NoteBlock.Image,
    autoFocus: Boolean = false,
) {
    div(classes = "image-block-content") {
        attributes["tabindex"] = "-1"
        attributes["onclick"] = "this.focus()"

        attributes["data-note-id"] = noteId.toString()
        attributes["data-block-id"] = block.blockId.toString()

        attributes["onkeydown"] = "handleTextBlockKeyDown(event, this)"

        if (autoFocus) {
            attributes["autofocus"] = "autofocus"
        }

        if (block.url == null) {
            label(classes = "image-upload") {
                input(classes = "image-upload-input") {
                    type = InputType.file
                    name = "image"
                    accept = "image/*"

                    hxPost = "/notes/$noteId/blocks/${block.blockId}/upload-image"
                    hxTrigger = "change"
                    hxTarget = "#$blockContainerId"
                    hxSwap = "outerHTML"
                    hxIndicator = "closest .image-block-content"

                    attributes["hx-encoding"] = "multipart/form-data"
                }

                span(classes = "image-upload-icon") {
                    +"＋"
                }

                span(classes = "image-upload-text") {
                    +"添加图片"
                }

                span(classes = "image-upload-loading") {
                    span(classes = "image-upload-spinner")
                    span(classes = "image-upload-loading-text") {
                        +"上传中..."
                    }
                }
            }
        } else {
            img(
                classes = "image-block-image",
                src = block.url,
            )

            div(classes = "image-block-loading-overlay") {
                span(classes = "image-upload-spinner")
                span(classes = "image-upload-loading-text") {
                    +"上传中..."
                }
            }
        }

        div(classes = "block-toolbar") {
            if (block.url != null) {
                label(classes = "block-toolbar-action") {
                    input(classes = "image-upload-input") {
                        type = InputType.file
                        name = "image"
                        accept = "image/*"

                        hxPost = "/notes/$noteId/blocks/${block.blockId}/image"
                        hxTrigger = "change"
                        hxTarget = "#$blockContainerId"
                        hxSwap = "outerHTML"
                        hxIndicator = "closest .image-block-content"

                        attributes["hx-encoding"] = "multipart/form-data"
                    }

                    +"替换"
                }
            }
        }
    }
}

private fun TagConsumer<*>.taskListItemBlock(
    noteId: Long,
    block: NoteBlock.TaskListItem,
    autoFocus: Boolean = false,
) {
    div(classes = "task-list-item") {
        input(type = InputType.checkBox, classes = "task-list-checkbox") {
            hxPost = "/notes/$noteId/blocks/${block.blockId}/checkbox"
            hxTrigger = "change"
            hxVals = "js:{check: this.checked}"
            hxSwap = "none"

            checked = block.checked
            attributes["aria-label"] = "标记任务为已完成"
        }

        textArea(classes = "text-block text-content task-list-text") {
            id = "block-input-${block.blockId}"
            this.autoFocus = autoFocus
            rows = "1"
            name = "text"
            hxPost = "/notes/$noteId/blocks/${block.blockId}/text"
            hxTrigger = "input changed delay:1s"
            hxSwap = "none"

            attributes["data-note-id"] = noteId.toString()
            attributes["data-block-id"] = block.blockId.toString()

            attributes["onkeydown"] = "handleTextBlockKeyDown(event, this)"

            +block.text
        }
    }
}

private fun TagConsumer<*>.bulletListItemBlock(
    noteId: Long,
    block: NoteBlock.BulletListItem,
    autoFocus: Boolean = false,
) {
    div(classes = "bullet-list-item") {
        attributes["style"] = "--indent: ${block.indent}"
        attributes["data-indent"] = block.indent.toString()

        span(classes = "bullet-list-marker") {
            attributes["aria-hidden"] = "true"
        }

        textArea(classes = "text-block text-content bullet-list-text") {
            id = "block-input-${block.blockId}"
            this.autoFocus = autoFocus
            rows = "1"
            name = "text"
            hxPost = "/notes/$noteId/blocks/${block.blockId}/text"
            hxTrigger = "input changed delay:1s"
            hxSwap = "none"

            attributes["data-note-id"] = noteId.toString()
            attributes["data-block-id"] = block.blockId.toString()

            attributes["onkeydown"] = "handleTextBlockKeyDown(event, this)"

            +block.text
        }
    }
}

private fun TagConsumer<*>.codeNoteBlock(
    noteId: Long,
    block: NoteBlock.Code,
    autoFocus: Boolean = false,
) {
    div {
        classes = if (autoFocus) {
            setOf("code-block", "is-editing")
        } else {
            setOf("code-block")
        }
        attributes["tabindex"] = "0"
        attributes["aria-label"] = "代码块"
        attributes["data-note-id"] = noteId.toString()
        attributes["data-block-id"] = block.blockId.toString()
        attributes["onkeydown"] = "handleTextBlockKeyDown(event, this)"

        div(classes = "block-toolbar") {
            button(classes = "block-toolbar-action", type = ButtonType.button) {
                attributes["onclick"] =
                    "setClipboard(this.closest('.code-block').querySelector('.code-block-preview code'))"
                +"复制"
            }
            button(classes = "block-toolbar-action", type = ButtonType.button) {
                attributes["onclick"] = "editCodeBlock(this.closest('.code-block'))"
                +"编辑"
            }
        }

        pre(classes = "code-block-preview") {
            code { +block.text }
        }
        textArea(classes = "code-block-editor") {
            id = "block-input-${block.blockId}"
            name = "text"
            rows = "3"
            attributes["aria-label"] = "代码"
            attributes["spellcheck"] = "false"
            attributes["autocapitalize"] = "off"
            attributes["autocomplete"] = "off"
            hxPost = "/notes/$noteId/blocks/${block.blockId}/text"
            hxTrigger = "input changed delay:1s, change"
            hxSwap = "none"
            attributes["onblur"] = "previewCodeBlock(this)"
            +block.text
        }
    }
}

private fun TagConsumer<*>.orderedListItemBlock(
    noteId: Long,
    block: NoteBlock.OrderedListItem,
    autoFocus: Boolean = false,
) {
    div(classes = "ordered-list-item") {
        attributes["style"] = "--indent: ${block.indent}"
        attributes["data-indent"] = block.indent.toString()

        span(classes = "ordered-list-marker") {
            attributes["aria-hidden"] = "true"
            +"1."
        }

        textArea(classes = "text-block text-content ordered-list-text") {
            id = "block-input-${block.blockId}"
            this.autoFocus = autoFocus
            rows = "1"
            name = "text"
            hxPost = "/notes/$noteId/blocks/${block.blockId}/text"
            hxTrigger = "input changed delay:1s"
            hxSwap = "none"

            attributes["data-note-id"] = noteId.toString()
            attributes["data-block-id"] = block.blockId.toString()

            attributes["onkeydown"] = "handleTextBlockKeyDown(event, this)"

            +block.text
        }
    }
}

private fun TagConsumer<*>.hrNoteBlock(
    noteId: Long,
    block: NoteBlock.Hr,
    autoFocus: Boolean = false,
) {
    div(classes = "hr-block") {
        attributes["tabindex"] = "-1"
        attributes["onclick"] = "this.focus()"
        attributes["data-note-id"] = noteId.toString()
        attributes["data-block-id"] = block.blockId.toString()
        attributes["onkeydown"] = "handleTextBlockKeyDown(event, this)"
        if (autoFocus) {
            attributes["autofocus"] = "autofocus"
        }
        hr(classes = "hr-line") {}
    }
}

private fun TagConsumer<*>.tableNoteBlock(
    noteId: Long,
    block: NoteBlock.Table,
    autoFocus: Boolean = false,
) {
    val tableRows = block.rows.ifEmpty { listOf(listOf("", ""), listOf("", "")) }
    div(classes = "table-block") {
        attributes["tabindex"] = "-1"
        attributes["data-note-id"] = noteId.toString()
        attributes["data-block-id"] = block.blockId.toString()
        attributes["onkeydown"] = "handleTextBlockKeyDown(event, this)"

        div(classes = "block-toolbar") {
            button(classes = "block-toolbar-action", type = ButtonType.button) {
                attributes["onclick"] = "addTableRow(this.closest('.table-block'))"
                +"+ 行"
            }
            button(classes = "block-toolbar-action", type = ButtonType.button) {
                attributes["onclick"] = "addTableCol(this.closest('.table-block'))"
                +"+ 列"
            }
            button(classes = "block-toolbar-action", type = ButtonType.button) {
                attributes["onclick"] = "removeTableRow(this.closest('.table-block'))"
                +"- 行"
            }
            button(classes = "block-toolbar-action", type = ButtonType.button) {
                attributes["onclick"] = "removeTableCol(this.closest('.table-block'))"
                +"- 列"
            }
        }

        div(classes = "table-scroll") {
            table(classes = "note-table") {
                thead {
                    tr {
                        tableRows.first().forEachIndexed { colIndex, cell ->
                            th {
                                textArea(classes = "table-cell-input table-cell-header") {
                                    rows = "1"
                                    if (autoFocus && colIndex == 0) {
                                        this.autoFocus = true
                                    }
                                    attributes["oninput"] = "scheduleTableSave(this.closest('.table-block'))"
                                    attributes["onkeydown"] = "handleTableCellKeyDown(event, this)"
                                    +cell
                                }
                            }
                        }
                    }
                }
                tbody {
                    tableRows.drop(1).forEach { row ->
                        tr {
                            row.forEach { cell ->
                                td {
                                    textArea(classes = "table-cell-input") {
                                        rows = "1"
                                        attributes["oninput"] = "scheduleTableSave(this.closest('.table-block'))"
                                        attributes["onkeydown"] = "handleTableCellKeyDown(event, this)"
                                        +cell
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun TagConsumer<*>.textNoteBlock(
    noteId: Long,
    block: NoteBlock.Text,
    autoFocus: Boolean = false,
) {
    val blockClass = when (block) {
        is NoteBlock.Text.Content -> "text-block text-content"
        is NoteBlock.Text.H1 -> "text-block text-t1"
        is NoteBlock.Text.H2 -> "text-block text-t2"
        is NoteBlock.Text.H3 -> "text-block text-t3"
        is NoteBlock.Text.H4 -> "text-block text-t4"
        is NoteBlock.Text.H5 -> "text-block text-t5"
        is NoteBlock.Text.H6 -> "text-block text-t6"
        is NoteBlock.Text.Quote -> "text-block text-quote"
    }
    textArea(classes = blockClass) {
        id = "block-input-${block.blockId}"
        this.autoFocus = autoFocus
        if (block is NoteBlock.Text.Content) {
            placeholder = "输入 / 呼出指令..."
        }

        rows = "1"
        name = "text"
        hxPost = "/notes/$noteId/blocks/${block.blockId}/text"
        hxTrigger = "input changed delay:1s"
        hxSwap = "none"

        attributes["data-note-id"] = noteId.toString()
        attributes["data-block-id"] = block.blockId.toString()

        attributes["onkeydown"] = "handleTextBlockKeyDown(event, this)"

        +block.text
    }
}

private val blockTypes = listOf(
    "h1",
    "h2",
    "h3",
    "h4",
    "h5",
    "h6",
    "text",
    "image",
    "task_list_item",
    "bullet_list_item",
    "ordered_list_item",
    "code",
    "hr",
    "quote",
    "table",
)

private fun TagConsumer<*>.folderSectionOptionsMenu() {
    dropdownMenu(
        menuClasses = "menu folder-section-menu",
        trigger = {
            attributes["aria-label"] = "文件夹选项"
            +"⋯"
        },
    ) {
        button(classes = "menu-item") {
            hxPost = "/notes/folders"
            hxTarget = "#folder_items"
            hxSwap = "afterbegin"
            attributes["onclick"] = "closeMenu(this)"

            +"新建文件夹"
        }
    }
}

private fun TagConsumer<*>.folderItemOptionsMenu(folderId: Long) {
    sideItemMenu(
        ariaLabel = "文件夹操作",
        menuClasses = "menu side-item-menu folder-item-menu",
    ) {
        sideMenuItem(label = "重命名") {
            hxPost = "/notes/folders/$folderId/name-editing"
            hxTarget = "closest .note-folder"
            hxSwap = "outerHTML"
            attributes["onclick"] = "closeMenu(this)"
        }

        sideMenuLink(href = "/notes/folders/$folderId/export", label = "导出") {
            attributes["onclick"] = "closeMenu(this)"
        }

        hr {}

        sideMenuItem(label = "删除", danger = true) {
            attributes["onclick"] = "closeMenu(this)"
            hxDelete = "/notes/folders/${folderId}"
            hxTarget = "closest .note-folder"
            hxSwap = "delete"
        }
    }
}

private fun TagConsumer<*>.noteItemOptionsMenu(noteId: Long, folder: NoteFolder?) {
    sideItemMenu(
        ariaLabel = "笔记操作",
        menuClasses = "menu side-item-menu note-item-menu",
    ) {
        sideMenuLink(href = "/notes/$noteId/export", label = "导出") {
            attributes["onclick"] = "closeMenu(this)"
        }
        sideMenuItem(label = "删除", danger = true) {
            hxDelete = "/notes/${noteId}"
            hxSwap = "delete"
            hxTarget = "closest .note-item"
            hxInclude = "#current-note-id"
        }

            hr {}

            details(classes = "menu-submenu") {
                summary(classes = "menu-item menu-submenu-trigger") {
                    hxGet = "/notes/$noteId/target_folder_list"
                    hxTrigger = "click"
                    hxTarget = "next .menu-submenu-content"
                    hxSwap = "innerHTML"
                    +"移动到文件夹 ›"
                }
                div(classes = "menu-submenu-content") {
                    p(classes = "menu-empty") { +"正在加载文件夹…" }
                }
                hr {}
                button(classes = "menu-item", type = ButtonType.button) {
                    attributes["onclick"] = "this.closest('.menu-submenu').removeAttribute('open')"
                    +"‹ 返回"
                }
            }

            if (folder != null) {

                h2(classes = "section-title") { +folder.name }

                button(classes = "menu-item") {
                    attributes["onclick"] = "closeMenu(this)"
                    hxPost = "/notes/${noteId}/change_folder?folderId=null"
                    hxTarget = "closest .note-folder"
                    hxSwap = "outerHTML"

                    +"移出文件夹"
                }
            }
        }
    }

private fun TagConsumer<*>.addBlockMenu(
    blockContainerId: String,
    noteId: Long,
    blockId: Long
) {
    dropdownMenu(
        menuClasses = "menu block-menu",
        trigger = {
            attributes["aria-label"] = "修改内容块"
            unsafe {
                raw("""<svg width="18" height="18" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true"><path d="M11 18c0 1.1-.9 2-2 2s-2-.9-2-2 .9-2 2-2 2 .9 2 2zm-2-8c-1.1 0-2 .9-2 2s.9 2 2 2 2-.9 2-2-.9-2-2-2zm0-6c-1.1 0-2 .9-2 2s.9 2 2 2 2-.9 2-2-.9-2-2-2zm6 4c1.1 0 2-.9 2-2s-.9-2-2-2-2 .9-2 2 .9 2 2 2zm0 2c-1.1 0-2 .9-2 2s.9 2 2 2 2-.9 2-2-.9-2-2-2zm0 6c-1.1 0-2 .9-2 2s.9 2 2 2 2-.9 2-2-.9-2-2-2z"/></svg>""")
            }
        },
    ) {
        blockTypes.forEach { item ->
            button(classes = "menu-item", type = ButtonType.button) {
                hxPost = "/notes/$noteId/blocks/$blockId/change-type?type=$item"

                hxTarget = "#$blockContainerId"
                hxSwap = "outerHTML"
                hxInclude = "#block-input-$blockId"
                attributes["onclick"] = "closeMenu(this)"

                when (item) {
                    "h1" -> +"一级标题"
                    "h2" -> +"二级标题"
                    "h3" -> +"三级标题"
                    "h4" -> +"四级标题"
                    "h5" -> +"五级标题"
                    "h6" -> +"六级标题"
                    "text" -> +"正文"
                    "image" -> +"图片"
                    "task_list_item" -> +"待办事项"
                    "bullet_list_item" -> +"无序列表"
                    "ordered_list_item" -> +"有序列表"
                    "code" -> +"代码块"
                    "hr" -> +"分割线"
                    "quote" -> +"引用"
                    "table" -> +"表格"
                }
            }
        }

        hr {}

        label(classes = "menu-item") {
            +"从文件导入 Markdown"
            input(type = InputType.file) {
                attributes["accept"] = ".md,text/markdown,text/plain"
                attributes["style"] = "display: none"
                attributes["onchange"] = "importMarkdownFromFile(this, $noteId, $blockId)"
            }
        }

        button(classes = "menu-item", type = ButtonType.button) {
            attributes["onclick"] = "importMarkdownFromClipboard(this, $noteId, $blockId)"
            +"从剪贴板导入 Markdown"
        }

        hr {}

        button(classes = "menu-item menu-item-danger", type = ButtonType.button) {
            attributes["onclick"] = "closeMenu(this); deleteBlock(this, $noteId, $blockId)"
            +"删除"
        }
    }
}

fun TagConsumer<*>.moveTargetFolderList(noteId: Long, folders: List<NoteFolder>) {
    if (folders.isEmpty()) {
        p(classes = "menu-empty") { +"暂无可用文件夹" }
    } else {
        folders.forEach { folder ->
            button(classes = "menu-item", type = ButtonType.button) {
                attributes["data-folder-id"] = folder.id.toString()
                hxPost = "/notes/${noteId}/change_folder?folderId=${folder.id}"
                hxSwap = "none"
                attributes["hx-sync"] = "closest .menu:drop"
                attributes["onclick"] = "closeMenu(this)"

                +folder.name
            }
        }
    }
}
