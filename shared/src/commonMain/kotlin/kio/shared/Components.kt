package kio.shared

import kotlinx.html.*

fun TagConsumer<*>.kioHead(
    title: String,
    stylesheets: List<String> = listOf("/static/app/app.css"),
    scripts: List<String> = emptyList(),
    deferScripts: List<String> = emptyList(),
) {
    head {
        meta(charset = "utf-8")
        meta(name = "viewport", content = "width=device-width, initial-scale=1")
        for (src in scripts) {
            script(src = src) {}
        }
        for (src in deferScripts) {
            script(src = src) { attributes["defer"] = "defer" }
        }
        link(rel = "stylesheet", href = "/static/shared/base.css")
        for (href in stylesheets) {
            link(rel = "stylesheet", href = href)
        }
        title { +title }
    }
}

fun TagConsumer<*>.appDialog(
    dialogId: String,
    title: String,
    closeLabel: String = "关闭",
    dialogClasses: String = "app-dialog",
    titleId: String? = null,
    content: DIV.() -> Unit,
) {
    dialog(classes = dialogClasses) {
        id = dialogId
        if (titleId != null) {
            attributes["aria-labelledby"] = titleId
        }
        div(classes = "dialog-content") {
            header(classes = "dialog-header") {
                h2 {
                    if (titleId != null) id = titleId
                    +title
                }
                button(type = ButtonType.button, classes = "dialog-close members-close") {
                    attributes["aria-label"] = closeLabel
                    attributes["onclick"] = "this.closest('dialog')?.close()"
                    +"×"
                }
            }
            content()
        }
    }
}

fun TagConsumer<*>.logoutFormButton(
    logoutUrl: String,
    label: String = "退出登录",
    icon: (SPAN.() -> Unit)? = null,
) {
    form(action = logoutUrl, method = FormMethod.post) {
        button(type = ButtonType.submit, classes = "logout-button") {
            if (icon != null) {
                span(classes = "logout-icon") {
                    attributes["aria-hidden"] = "true"
                    icon()
                }
            }
            +label
        }
    }
}

fun TagConsumer<*>.appSidebarFooterLink(
    href: String,
    label: String,
) {
    a(href = href, classes = "logout-button") {
        +label
    }
}

fun TagConsumer<*>.sidebarHeader(
    title: String,
    actions: DIV.() -> Unit = {},
) {
    header(classes = "sidebar-header") {
        div(classes = "sidebar-header-top") {
            h1(classes = "sidebar-title") { +title }
            div(classes = "sidebar-actions") {
                actions()
            }
        }
    }
}

fun DIV.sidebarIconButton(
    ariaLabel: String,
    title: String = ariaLabel,
    block: BUTTON.() -> Unit,
) {
    button(type = ButtonType.button, classes = "icon-action-btn") {
        attributes["aria-label"] = ariaLabel
        attributes["title"] = title
        block()
    }
}

fun TagConsumer<*>.sideItemMenu(
    ariaLabel: String = "选项",
    menuClasses: String = "menu side-item-menu",
    items: DIV.() -> Unit,
) {
    details(classes = menuClasses) {
        summary(classes = "menu-trigger") {
            attributes["aria-label"] = ariaLabel
            +"⋯"
        }
        div(classes = "menu-popup") {
            items()
        }
    }
}

fun DIV.sideMenuItem(
    label: String,
    danger: Boolean = false,
    block: BUTTON.() -> Unit = {},
) {
    val itemClasses = if (danger) "menu-item menu-item-danger" else "menu-item"
    button(type = ButtonType.button, classes = itemClasses) {
        block()
        +label
    }
}

fun DIV.sideMenuLink(
    href: String,
    label: String,
    danger: Boolean = false,
    block: A.() -> Unit = {},
) {
    val itemClasses = if (danger) "menu-item menu-item-danger" else "menu-item"
    a(href = href, classes = itemClasses) {
        block()
        +label
    }
}
