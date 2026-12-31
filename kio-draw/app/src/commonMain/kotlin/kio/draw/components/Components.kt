package kio.draw.components

import kio.draw.database.DrawingEntity
import kio.draw.database.DrawingMetaEntity
import kio.shared.hxDelete
import kio.shared.hxGet
import kio.shared.hxPost
import kio.shared.hxPushUrl
import kio.shared.hxSwap
import kio.shared.hxTarget
import kio.shared.hxVals
import kio.shared.logoutFormButton
import kio.shared.sideItemMenu
import kio.shared.sideMenuItem
import kio.shared.sidebarHeader
import kio.shared.sidebarIconButton
import kotlinx.html.*

fun TagConsumer<*>.drawingWorkspaceEmpty() {
    div(classes = "draw-empty") {
        p { +"选择左侧画作，或点击右上角 + 新建画布" }
    }
}

fun TagConsumer<*>.drawAsideMenu(
    drawings: List<DrawingMetaEntity>,
    selectedDrawingId: Long?,
    logoutUrl: String,
) {
    val listId = "drawing-list-items"

    sidebarHeader(title = "Kdraw") {
        sidebarIconButton(ariaLabel = "新建画布") {
            hxPost = "/drawings"
            hxTarget = "#$listId"
            hxSwap = "afterbegin"
            attributes["hx-on:click"] =
                """
                document.querySelectorAll('.side-item.selected')
                    .forEach(it => it.classList.remove('selected'))
                """.trimIndent()
            +"+"
        }
    }

    div(classes = "sidebar-content") {
        section(classes = "sidebar-drawings") {
            div(classes = "section-header") {
                h2(classes = "section-title") { +"Drawings" }
            }
            ul(classes = "drawing-list") {
                id = listId
                drawingList(drawings, selectedDrawingId)
            }
        }
    }

    div(classes = "sidebar-footer") {
        logoutFormButton(logoutUrl = logoutUrl)
    }
}

fun TagConsumer<*>.drawingList(
    drawings: List<DrawingMetaEntity>,
    selectedDrawingId: Long?,
) {
    for (drawing in drawings) {
        drawingListItem(
            id = drawing.id,
            title = drawing.title,
            selected = drawing.id == selectedDrawingId,
        )
    }
}

fun TagConsumer<*>.drawingListItem(
    id: Long,
    title: String,
    selected: Boolean,
) {
    val itemClasses = if (selected) "side-item selected" else "side-item"
    li(classes = itemClasses) {
        this.id = "drawing-item-$id"
        a(href = "/drawings/$id", classes = "side-item-link") {
            hxGet = "/drawings/$id"
            hxTarget = "#draw-workspace"
            hxSwap = "innerHTML"
            hxPushUrl = "true"
            attributes["hx-on:click"] =
                """
                document.querySelectorAll('.side-item.selected')
                    .forEach(it => it.classList.remove('selected'));
                this.closest('.side-item').classList.add('selected');
                """.trimIndent()
            span(classes = "side-item-name") {
                this.id = "drawing-item-title-$id"
                +title
            }
        }
        sideItemMenu(ariaLabel = "画作选项") {
            sideMenuItem(label = "删除", danger = true) {
                hxDelete = "/drawings/$id"
                hxTarget = "#drawing-item-$id"
                hxSwap = "outerHTML"
                hxVals = "js:{activeId: document.getElementById('draw-editor')?.dataset?.drawingId || ''}"
            }
        }
    }
}

fun TagConsumer<*>.drawingEditor(drawing: DrawingEntity) {
    val drawingId = drawing.id
    div(classes = "draw-editor") {
        id = "draw-editor"
        attributes["data-drawing-id"] = drawingId.toString()

        header(classes = "draw-toolbar") {
            div(classes = "draw-toolbar-left") {
                input(type = InputType.text, classes = "app-input draw-title-input") {
                    id = "drawing-title"
                    value = drawing.title
                    placeholder = "画作名称"
                }
                span(classes = "draw-brush-badge") {
                    span(classes = "draw-brush-dot") {}
                    +"黑色画笔"
                }
            }
            div(classes = "draw-toolbar-right") {
                span(classes = "draw-save-status") {
                    id = "save-status"
                    +"已加载"
                }
                button(type = ButtonType.button, classes = "btn-secondary") {
                    id = "clear-drawing-btn"
                    +"清空"
                }
                button(type = ButtonType.button, classes = "btn-primary") {
                    id = "save-drawing-btn"
                    +"保存"
                }
            }
        }

        div(classes = "draw-canvas-stage") {
            canvas(classes = "draw-canvas") {
                id = "draw-canvas"
                attributes["width"] = "1200"
                attributes["height"] = "800"
            }
        }

        textArea(classes = "draw-initial-data") {
            id = "initial-canvas-data"
            attributes["hidden"] = "hidden"
            +drawing.canvasData
        }
    }
}
