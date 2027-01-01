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
        script(src = "/static/shared/base.js") { attributes["defer"] = "defer" }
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

fun TagConsumer<*>.userAvatar(
    name: String,
    key: Any? = null,
    avatarUrl: String? = null,
    classes: String = "sidebar-account-avatar",
) {
    if (!avatarUrl.isNullOrBlank()) {
        img(src = avatarUrl, alt = name, classes = "$classes user-avatar-image")
        return
    }
    val avatar = defaultUserAvatar(name = name, key = key)
    span(classes = classes) {
        attributes["aria-hidden"] = "true"
        attributes["style"] = "background-color: ${avatar.backgroundColorHex}; color: #ffffff;"
        +avatar.initial
    }
}

fun TagConsumer<*>.sidebarAccountMenu(
    nickname: String,
    username: String? = null,
    userId: Long? = null,
    avatarUrl: String? = null,
    accountUrl: String? = null,
    logoutUrl: String,
) {
    val displayName = nickname.ifBlank { username.orEmpty() }
    dropdownMenu(
        menuClasses = "menu sidebar-account-menu",
        triggerClasses = "sidebar-account",
        trigger = {
            attributes["aria-label"] = "账号菜单"
            userAvatar(
                name = displayName,
                key = userId ?: username ?: displayName,
                avatarUrl = avatarUrl,
                classes = "sidebar-account-avatar",
            )
            div(classes = "sidebar-account-meta") {
                span(classes = "sidebar-account-name") {
                    +displayName
                }
                if (!username.isNullOrBlank() && username != displayName) {
                    span(classes = "sidebar-account-username") {
                        +"@$username"
                    }
                }
            }
        },
    ) {
        if (!accountUrl.isNullOrBlank()) {
            sideMenuLink(href = accountUrl, label = "账号管理")
            hr {}
        }
        form(action = logoutUrl, method = FormMethod.post) {
            button(type = ButtonType.submit, classes = "menu-item menu-item-danger") {
                +"退出登录"
            }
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

fun TagConsumer<*>.sidebarToggle() {
    input(type = InputType.checkBox, classes = "sidebar-toggle-input") {
        id = "sidebar-toggle"
        attributes["aria-hidden"] = "true"
    }
    label(classes = "sidebar-toggle") {
        htmlFor = "sidebar-toggle"
        attributes["aria-label"] = "切换侧边栏"
        unsafe {
            raw("""<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M19 12H5M11 6l-6 6 6 6"/></svg>""")
        }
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

fun TagConsumer<*>.dropdownMenu(
    menuClasses: String = "menu",
    triggerClasses: String = "menu-trigger",
    popupClasses: String = "menu-popup",
    trigger: SUMMARY.() -> Unit,
    content: DIV.() -> Unit,
) {
    details(classes = menuClasses) {
        summary(classes = triggerClasses) {
            trigger()
        }
        div(classes = popupClasses) {
            content()
        }
    }
}

fun FlowContent.dropdownMenu(
    menuClasses: String = "menu",
    triggerClasses: String = "menu-trigger",
    popupClasses: String = "menu-popup",
    trigger: SUMMARY.() -> Unit,
    content: DIV.() -> Unit,
) = consumer.dropdownMenu(menuClasses, triggerClasses, popupClasses, trigger, content)

fun TagConsumer<*>.sideItemMenu(
    ariaLabel: String = "选项",
    menuClasses: String = "menu side-item-menu",
    items: DIV.() -> Unit,
) {
    dropdownMenu(
        menuClasses = menuClasses,
        trigger = {
            attributes["aria-label"] = ariaLabel
            +"⋯"
        },
        content = items,
    )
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

fun FlowContent.primaryButton(
    label: String,
    type: ButtonType = ButtonType.button,
    extraClasses: String = "",
    block: BUTTON.() -> Unit = {},
) {
    val classes = if (extraClasses.isBlank()) "btn-primary" else "btn-primary $extraClasses"
    button(type = type, classes = classes) {
        block()
        +label
    }
}

fun FlowContent.secondaryButton(
    label: String,
    type: ButtonType = ButtonType.button,
    extraClasses: String = "",
    block: BUTTON.() -> Unit = {},
) {
    val classes = if (extraClasses.isBlank()) "btn-secondary" else "btn-secondary $extraClasses"
    button(type = type, classes = classes) {
        block()
        +label
    }
}

fun FlowContent.dialogCancelButton(
    label: String = "取消",
    extraClasses: String = "",
    block: BUTTON.() -> Unit = {},
) {
    secondaryButton(label = label, type = ButtonType.button, extraClasses = extraClasses) {
        attributes["onclick"] = "this.closest('dialog')?.close()"
        block()
    }
}

fun FlowContent.sideInlineEditorInput(
    commitUrl: String,
    value: String,
    ariaLabel: String,
    hxTarget: String,
    hxSwap: String = "outerHTML",
    name: String = "name",
    extraClasses: String = "",
    selectOnFocus: Boolean = true,
    block: INPUT.() -> Unit = {},
) {
    val classes = if (extraClasses.isBlank()) "side-inline-input" else "side-inline-input $extraClasses"
    textInput(classes = classes) {
        this.name = name
        this.value = value
        this.autoFocus = true
        attributes["aria-label"] = ariaLabel
        if (selectOnFocus) {
            attributes["onfocus"] = "this.select(); this.removeAttribute('onfocus')"
        }
        hxPost = commitUrl
        hxTrigger = "keydown[key=='Enter' && !isComposing], blur"
        this.hxTarget = hxTarget
        this.hxSwap = hxSwap
        attributes["hx-sync"] = "this:drop"
        block()
    }
}

data class SlashCommandItem(
    val id: String,
    val label: String,
    val hint: String = "/$id",
    val keywords: List<String> = emptyList(),
    val danger: Boolean = false,
)

fun TagConsumer<*>.slashCommandMenu(
    items: List<SlashCommandItem>,
    id: String = "slash-command-menu",
    emptyText: String = "无匹配指令",
) {
    div(classes = "slash-command-menu") {
        this.id = id
        attributes["popover"] = "manual"
        attributes["role"] = "listbox"

        items.forEach { item ->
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

fun FlowContent.slashCommandMenu(
    items: List<SlashCommandItem>,
    id: String = "slash-command-menu",
    emptyText: String = "无匹配指令",
) = consumer.slashCommandMenu(items = items, id = id, emptyText = emptyText)
