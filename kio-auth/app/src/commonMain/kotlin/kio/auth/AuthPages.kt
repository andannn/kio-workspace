package kio.auth

import io.ktor.http.HttpStatusCode
import io.ktor.http.encodeURLParameter
import kio.http.CallContext
import kio.http.respondHtml
import kio.shared.hxConfirm
import kio.shared.hxDelete
import kio.shared.hxPost
import kio.shared.hxSwap
import kio.shared.hxTarget
import kio.shared.kioHead
import kio.shared.primaryButton
import kio.shared.secondaryButton
import kio.shared.userAvatar
import kotlinx.html.*

suspend fun CallContext.authLoginPage(
    redirect: String? = null,
    resetSuccess: Boolean = false,
) {
    respondHtml(status = HttpStatusCode.OK) {
        authHead("登录 - Kio Auth")
        body(classes = "app-center-page") {
            main(classes = "app-card auth-card") {
                h1 { +"登录" }
                p(classes = "subtitle") { +"使用你的 Kio 账号登录" }

                if (resetSuccess) {
                    p(classes = "settings-success") {
                        +"密码重置成功，请使用新密码登录。"
                    }
                }

                p(classes = "app-error") {
                    id = "auth-error"
                }

                form(action = "/login", method = FormMethod.post) {
                    attributes["novalidate"] = ""
                    hxPost = "/login"
                    hxTarget = "#auth-error"
                    hxSwap = "outerHTML"
                    attributes["hx-disabled-elt"] = "find button"
                    if (!redirect.isNullOrBlank()) {
                        input(type = InputType.hidden, name = "redirect") {
                            value = redirect
                        }
                    }

                    label {
                        htmlFor = "username"
                        +"用户名 / 邮箱"
                    }
                    input(type = InputType.text, name = "username", classes = "app-input") {
                        id = "username"
                        placeholder = "请输入用户名或已认证邮箱"
                        autoComplete = "username"
                        autoFocus = true
                        required = true
                    }

                    label {
                        htmlFor = "password"
                        +"密码"
                    }
                    input(type = InputType.password, name = "password", classes = "app-input") {
                        id = "password"
                        placeholder = "请输入密码"
                        autoComplete = "current-password"
                        required = true
                    }

                    val resetPasswordHref = if (redirect.isNullOrBlank()) {
                        "/password/reset"
                    } else {
                        "/password/reset?redirect=${redirect.encodeURLParameter()}"
                    }
                    div(classes = "auth-forgot-row") {
                        a(href = resetPasswordHref) { +"忘记密码？" }
                    }

                    primaryButton(label = "登录", type = ButtonType.submit, extraClasses = "auth-submit")
                }

                div(classes = "auth-divider") {
                    span { +"或" }
                }

                val emailLoginHref = if (redirect.isNullOrBlank()) {
                    "/login/email"
                } else {
                    "/login/email?redirect=${redirect.encodeURLParameter()}"
                }
                a(href = emailLoginHref, classes = "btn-secondary passkey-button auth-link-button") {
                    +"使用邮箱验证码登录"
                }

                val passkeyLoginHref = if (redirect.isNullOrBlank()) {
                    "/login/passkey"
                } else {
                    "/login/passkey?redirect=${redirect.encodeURLParameter()}"
                }
                a(href = passkeyLoginHref, classes = "btn-secondary passkey-button auth-link-button") {
                    +"使用 Passkey 登录"
                }

                val registerHref = if (redirect.isNullOrBlank()) {
                    "/register"
                } else {
                    "/register?redirect=${redirect.encodeURLParameter()}"
                }
                p(classes = "footer") {
                    +"还没有账号？"
                    a(href = registerHref) { +"注册账号" }
                }
            }
        }
    }
}

suspend fun CallContext.authEmailLoginPage(
    redirect: String? = null,
) {
    respondHtml(status = HttpStatusCode.OK) {
        authHead("邮箱验证码登录 - Kio Auth")
        body(classes = "app-center-page") {
            main(classes = "app-card auth-card") {
                h1 { +"邮箱验证码登录" }
                p(classes = "subtitle") { +"使用已绑定邮箱接收验证码登录" }

                p(classes = "app-error") {
                    id = "auth-error"
                }

                div {
                    id = "login-email-form"
                    form(action = "/login/email/send", method = FormMethod.post) {
                        attributes["novalidate"] = ""
                        hxPost = "/login/email/send"
                        hxTarget = "#auth-error"
                        hxSwap = "outerHTML"
                        attributes["hx-disabled-elt"] = "find button"
                        if (!redirect.isNullOrBlank()) {
                            input(type = InputType.hidden, name = "redirect") {
                                value = redirect
                            }
                        }

                        label {
                            htmlFor = "login-email"
                            +"邮箱地址"
                        }
                        input(type = InputType.email, name = "email", classes = "app-input") {
                            id = "login-email"
                            placeholder = "name@example.com"
                            autoComplete = "email"
                            autoFocus = true
                            required = true
                        }

                        primaryButton(label = "发送验证码", type = ButtonType.submit, extraClasses = "auth-submit")
                    }
                }

                val loginHref = if (redirect.isNullOrBlank()) {
                    "/login"
                } else {
                    "/login?redirect=${redirect.encodeURLParameter()}"
                }
                p(classes = "footer") {
                    a(href = loginHref) { +"← 返回密码登录" }
                }
            }
        }
    }
}

suspend fun CallContext.authPasskeyLoginPage(
    redirect: String? = null,
) {
    respondHtml(status = HttpStatusCode.OK) {
        authHead("Passkey 登录 - Kio Auth")
        body(classes = "app-center-page") {
            main(classes = "app-card auth-card") {
                h1 { +"Passkey 登录" }
                p(classes = "subtitle") { +"使用设备生物识别或安全密钥登录" }

                if (!redirect.isNullOrBlank()) {
                    input(type = InputType.hidden, name = "redirect") {
                        value = redirect
                    }
                }

                p(classes = "app-error") { id = "passkey-login-error" }
                primaryButton(label = "使用 Passkey 登录", extraClasses = "auth-submit") {
                    id = "passkey-login-btn"
                    attributes["onclick"] = "window.loginWithPasskey()"
                }

                val loginHref = if (redirect.isNullOrBlank()) {
                    "/login"
                } else {
                    "/login?redirect=${redirect.encodeURLParameter()}"
                }
                p(classes = "footer") {
                    a(href = loginHref) { +"← 返回密码登录" }
                }
            }
        }
    }
}

fun TagConsumer<*>.emailLoginVerifyForm(
    email: String,
    hint: String,
    redirect: String? = null,
) {
    div {
        id = "login-email-form"
        attributes["hx-swap-oob"] = "true"
        form(action = "/login/email/verify", method = FormMethod.post) {
            attributes["novalidate"] = ""
            hxPost = "/login/email/verify"
            hxTarget = "#auth-error"
            hxSwap = "outerHTML"
            attributes["hx-disabled-elt"] = "find button"
            input(type = InputType.hidden, name = "email") {
                value = email
            }
            if (!redirect.isNullOrBlank()) {
                input(type = InputType.hidden, name = "redirect") {
                    value = redirect
                }
            }
            p(classes = "settings-success") {
                +hint
            }
            label {
                htmlFor = "login-email-code"
                +"验证码"
            }
            input(type = InputType.text, name = "code", classes = "app-input") {
                id = "login-email-code"
                placeholder = "请输入 6 位验证码"
                maxLength = "6"
                autoComplete = "one-time-code"
                autoFocus = true
                required = true
            }
            primaryButton(label = "登录", type = ButtonType.submit, extraClasses = "auth-submit")
        }
    }
}

suspend fun CallContext.authPasswordResetPage(
    redirect: String? = null,
) {
    respondHtml(status = HttpStatusCode.OK) {
        authHead("重置密码 - Kio Auth")
        body(classes = "app-center-page") {
            main(classes = "app-card auth-card") {
                h1 { +"重置密码" }
                p(classes = "subtitle") { +"仅支持已绑定并认证的邮箱接收验证码" }

                p(classes = "app-error") {
                    id = "auth-error"
                }

                div {
                    id = "password-reset-form"
                    form(action = "/password/reset/send", method = FormMethod.post) {
                        attributes["novalidate"] = ""
                        hxPost = "/password/reset/send"
                        hxTarget = "#auth-error"
                        hxSwap = "outerHTML"
                        attributes["hx-disabled-elt"] = "find button"
                        if (!redirect.isNullOrBlank()) {
                            input(type = InputType.hidden, name = "redirect") {
                                value = redirect
                            }
                        }

                        label {
                            htmlFor = "reset-email"
                            +"邮箱地址"
                        }
                        input(type = InputType.email, name = "email", classes = "app-input") {
                            id = "reset-email"
                            placeholder = "name@example.com"
                            autoComplete = "email"
                            autoFocus = true
                            required = true
                        }

                        primaryButton(label = "发送验证码", type = ButtonType.submit, extraClasses = "auth-submit")
                    }
                }

                val loginHref = if (redirect.isNullOrBlank()) {
                    "/login"
                } else {
                    "/login?redirect=${redirect.encodeURLParameter()}"
                }
                p(classes = "footer") {
                    a(href = loginHref) { +"← 返回密码登录" }
                }
            }
        }
    }
}

fun TagConsumer<*>.passwordResetConfirmForm(
    email: String,
    hint: String,
    redirect: String? = null,
) {
    div {
        id = "password-reset-form"
        attributes["hx-swap-oob"] = "true"
        form(action = "/password/reset/confirm", method = FormMethod.post) {
            attributes["novalidate"] = ""
            hxPost = "/password/reset/confirm"
            hxTarget = "#auth-error"
            hxSwap = "outerHTML"
            attributes["hx-disabled-elt"] = "find button"
            input(type = InputType.hidden, name = "email") {
                value = email
            }
            if (!redirect.isNullOrBlank()) {
                input(type = InputType.hidden, name = "redirect") {
                    value = redirect
                }
            }
            p(classes = "settings-success") {
                +hint
            }
            label {
                htmlFor = "reset-code"
                +"验证码"
            }
            input(type = InputType.text, name = "code", classes = "app-input") {
                id = "reset-code"
                placeholder = "请输入 6 位验证码"
                maxLength = "6"
                autoComplete = "one-time-code"
                autoFocus = true
                required = true
            }
            label {
                htmlFor = "reset-new-password"
                +"新密码"
            }
            input(type = InputType.password, name = "newPassword", classes = "app-input") {
                id = "reset-new-password"
                placeholder = "请设置新密码"
                autoComplete = "new-password"
                required = true
            }
            label {
                htmlFor = "reset-confirm-password"
                +"确认新密码"
            }
            input(type = InputType.password, name = "confirmPassword", classes = "app-input") {
                id = "reset-confirm-password"
                placeholder = "请再次输入新密码"
                autoComplete = "new-password"
                required = true
            }
            primaryButton(label = "重置密码", type = ButtonType.submit, extraClasses = "auth-submit")
        }
    }
}

suspend fun CallContext.authRegisterPage(
    redirect: String? = null,
) {
    respondHtml(status = HttpStatusCode.OK) {
        authHead("注册账号 - Kio Auth")
        body(classes = "app-center-page") {
            main(classes = "app-card auth-card") {
                h1 { +"注册账号" }
                p(classes = "subtitle") { +"创建一个 Kio 账号" }

                p(classes = "app-error") {
                    id = "auth-error"
                }

                form(action = "/register", method = FormMethod.post) {
                    hxPost = "/register"
                    hxTarget = "#auth-error"
                    hxSwap = "outerHTML"
                    attributes["hx-disabled-elt"] = "find button"
                    if (!redirect.isNullOrBlank()) {
                        input(type = InputType.hidden, name = "redirect") {
                            value = redirect
                        }
                    }

                    label {
                        htmlFor = "username"
                        +"用户名"
                    }
                    input(type = InputType.text, name = "username", classes = "app-input") {
                        id = "username"
                        placeholder = "请输入用户名"
                        autoComplete = "username"
                        autoFocus = true
                        required = true
                    }

                    label {
                        htmlFor = "nickname"
                        +"昵称（可选）"
                    }
                    input(type = InputType.text, name = "nickname", classes = "app-input") {
                        id = "nickname"
                        placeholder = "显示名称"
                        autoComplete = "nickname"
                    }

                    label {
                        htmlFor = "password"
                        +"密码"
                    }
                    input(type = InputType.password, name = "password", classes = "app-input") {
                        id = "password"
                        placeholder = "请设置密码"
                        autoComplete = "new-password"
                        required = true
                    }

                    label {
                        htmlFor = "confirmPassword"
                        +"确认密码"
                    }
                    input(type = InputType.password, name = "confirmPassword", classes = "app-input") {
                        id = "confirmPassword"
                        placeholder = "请再次输入密码"
                        autoComplete = "new-password"
                        required = true
                    }

                    primaryButton(label = "注册", type = ButtonType.submit, extraClasses = "auth-submit")
                }

                val loginHref = if (redirect.isNullOrBlank()) {
                    "/login"
                } else {
                    "/login?redirect=${redirect.encodeURLParameter()}"
                }
                p(classes = "footer") {
                    +"已有账号？"
                    a(href = loginHref) { +"登录" }
                }
            }
        }
    }
}

suspend fun CallContext.authAccountPage(
    userId: Long,
    username: String,
    nickname: String,
    passkeys: List<PasskeyCredential>,
    avatarKey: String? = null,
    email: String? = null,
    emailVerified: Boolean = false,
    avatarUpdated: Boolean = false,
    nicknameUpdated: Boolean = false,
    passwordUpdated: Boolean = false,
) {
    respondHtml(status = HttpStatusCode.OK) {
        authHead("账号管理 - Kio Auth")
        body(classes = "settings-page") {
            main(classes = "settings-container") {
                header(classes = "settings-header") {
                    h1 { +"账号管理" }
                    p(classes = "settings-subtitle") { +"管理你的 Kio 账号" }
                }

                if (avatarUpdated) {
                    p(classes = "settings-success") {
                        +"头像已更新。"
                    }
                }

                if (nicknameUpdated) {
                    p(classes = "settings-success") {
                        +"昵称已更新。"
                    }
                }

                if (passwordUpdated) {
                    p(classes = "settings-success") {
                        +"密码已更新，其他设备登录已失效。"
                    }
                }

                section(classes = "settings-group") {
                    h2(classes = "settings-group-title") { +"基本信息" }
                    div(classes = "settings-list") {
                        a(href = "/account/avatar", classes = "settings-row settings-row-link") {
                            div(classes = "settings-row-content") {
                                span(classes = "settings-row-title") { +"头像" }
                            }
                            div(classes = "settings-row-trailing") {
                                userAvatar(
                                    name = nickname.ifBlank { username },
                                    key = userId,
                                    avatarUrl = avatarKey?.let { "/avatars/$it" },
                                    classes = "settings-avatar-thumb",
                                )
                                span(classes = "settings-chevron") {
                                    attributes["aria-hidden"] = "true"
                                    +"›"
                                }
                            }
                        }
                        a(href = "/account/nickname", classes = "settings-row settings-row-link") {
                            div(classes = "settings-row-content") {
                                span(classes = "settings-row-title") { +"昵称" }
                            }
                            div(classes = "settings-row-trailing") {
                                span(classes = "settings-row-value") { +nickname }
                                span(classes = "settings-chevron") {
                                    attributes["aria-hidden"] = "true"
                                    +"›"
                                }
                            }
                        }
                        div(classes = "settings-row") {
                            div(classes = "settings-row-content") {
                                span(classes = "settings-row-title") { +"用户名" }
                            }
                            span(classes = "settings-row-value") { +"@$username" }
                        }
                        a(href = "/account/email", classes = "settings-row settings-row-link") {
                            div(classes = "settings-row-content") {
                                span(classes = "settings-row-title") { +"邮箱" }
                            }
                            div(classes = "settings-row-trailing") {
                                span(classes = "settings-row-value") {
                                    if (email.isNullOrBlank()) {
                                        +"未绑定"
                                    } else if (emailVerified) {
                                        +email
                                    } else {
                                        +"$email（未认证）"
                                    }
                                }
                                span(classes = "settings-chevron") {
                                    attributes["aria-hidden"] = "true"
                                    +"›"
                                }
                            }
                        }
                    }
                }

                section(classes = "settings-group") {
                    h2(classes = "settings-group-title") { +"安全设置" }
                    div(classes = "settings-list") {
                        a(href = "/account/passkey", classes = "settings-row settings-row-link") {
                            div(classes = "settings-row-content") {
                                span(classes = "settings-row-title") { +"Passkey" }
                            }
                            div(classes = "settings-row-trailing") {
                                span(classes = "settings-row-value") {
                                    if (passkeys.isEmpty()) {
                                        +"未设置"
                                    } else {
                                        +"已设置 ${passkeys.size} 个"
                                    }
                                }
                                span(classes = "settings-chevron") {
                                    attributes["aria-hidden"] = "true"
                                    +"›"
                                }
                            }
                        }
                        a(href = "/account/password", classes = "settings-row settings-row-link") {
                            div(classes = "settings-row-content") {
                                span(classes = "settings-row-title") { +"密码" }
                            }
                            div(classes = "settings-row-trailing") {
                                span(classes = "settings-row-value") { +"修改密码" }
                                span(classes = "settings-chevron") {
                                    attributes["aria-hidden"] = "true"
                                    +"›"
                                }
                            }
                        }
                    }
                }

                section(classes = "settings-group") {
                    div(classes = "settings-list") {
                        form(action = "/logout", method = FormMethod.post) {
                            button(type = ButtonType.submit, classes = "settings-row settings-row-button settings-row-danger") {
                                +"退出登录"
                            }
                        }
                    }
                }
            }
        }
    }
}

suspend fun CallContext.authAccountAvatarPage(
    userId: Long,
    username: String,
    nickname: String,
    avatarKey: String? = null,
) {
    val displayName = nickname.ifBlank { username }
    respondHtml(status = HttpStatusCode.OK) {
        authHead("修改头像 - Kio Auth")
        body(classes = "settings-page") {
            main(classes = "settings-container") {
                header(classes = "settings-header") {
                    a(href = "/account", classes = "settings-back-link") { +"← 返回账号管理" }
                    h1 { +"修改头像" }
                    p(classes = "settings-subtitle") { +"上传新头像，支持常见图片格式" }
                }

                section(classes = "settings-group") {
                    div(classes = "settings-list") {
                        form(
                            action = "/account/avatar",
                            method = FormMethod.post,
                            encType = FormEncType.multipartFormData,
                            classes = "settings-form-block settings-avatar-form",
                        ) {
                            hxPost = "/account/avatar"
                            attributes["hx-encoding"] = "multipart/form-data"
                            hxTarget = "#avatar-error"
                            hxSwap = "outerHTML"
                            attributes["hx-disabled-elt"] = "find button"

                            label(classes = "settings-avatar-picker") {
                                htmlFor = "avatar"
                                span(classes = "settings-avatar-preview-wrap") {
                                    id = "avatar-preview-wrap"
                                    userAvatar(
                                        name = displayName,
                                        key = userId,
                                        avatarUrl = avatarKey?.let { "/avatars/$it" },
                                        classes = "settings-avatar-preview",
                                    )
                                }
                                span(classes = "settings-avatar-picker-hint") {
                                    id = "avatar-file-name"
                                    +"点击头像选择图片"
                                }
                            }
                            input(type = InputType.file, name = "avatar", classes = "settings-file-hidden") {
                                id = "avatar"
                                accept = "image/*"
                            }

                            primaryButton(label = "保存头像", type = ButtonType.submit, extraClasses = "auth-submit") {
                                id = "avatar-submit-btn"
                                disabled = true
                            }
                        }
                    }
                    p(classes = "app-error") {
                        id = "avatar-error"
                    }
                }

                if (avatarKey != null) {
                    section(classes = "settings-group") {
                        div(classes = "settings-list") {
                            form(action = "/account/avatar/reset", method = FormMethod.post) {
                                hxPost = "/account/avatar/reset"
                                hxConfirm = "确定要恢复默认头像吗？"
                                attributes["hx-disabled-elt"] = "find button"
                                button(type = ButtonType.submit, classes = "settings-row settings-row-button settings-row-danger") {
                                    +"恢复默认头像"
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

suspend fun CallContext.authAccountNicknamePage(
    currentNickname: String,
) {
    respondHtml(status = HttpStatusCode.OK) {
        authHead("修改昵称 - Kio Auth")
        body(classes = "settings-page") {
            main(classes = "settings-container") {
                header(classes = "settings-header") {
                    a(href = "/account", classes = "settings-back-link") { +"← 返回账号管理" }
                    h1 { +"修改昵称" }
                    p(classes = "settings-subtitle") { +"设置你在 Kio 服务中显示的名称" }
                }

                section(classes = "settings-group") {
                    div(classes = "settings-list") {
                        form(action = "/account/nickname", method = FormMethod.post, classes = "settings-form-block") {
                            attributes["novalidate"] = ""
                            hxPost = "/account/nickname"
                            hxTarget = "#nickname-error"
                            hxSwap = "outerHTML"
                            attributes["hx-disabled-elt"] = "find button"

                            label {
                                htmlFor = "nickname"
                                +"昵称"
                            }
                            input(type = InputType.text, name = "nickname", classes = "app-input") {
                                id = "nickname"
                                value = currentNickname
                                placeholder = "请输入新昵称"
                                autoComplete = "nickname"
                                maxLength = "64"
                                autoFocus = true
                                required = true
                            }

                            primaryButton(label = "保存昵称", type = ButtonType.submit, extraClasses = "auth-submit")
                        }
                    }
                    p(classes = "app-error") {
                        id = "nickname-error"
                    }
                }
            }
        }
    }
}

suspend fun CallContext.authAccountPasswordPage(
    emailVerified: Boolean = false,
) {
    respondHtml(status = HttpStatusCode.OK) {
        authHead("修改密码 - Kio Auth")
        body(classes = "settings-page") {
            main(classes = "settings-container") {
                header(classes = "settings-header") {
                    a(href = "/account", classes = "settings-back-link") { +"← 返回账号管理" }
                    h1 { +"修改密码" }
                    p(classes = "settings-subtitle") { +"更新你的登录密码，修改后其他设备将需要重新登录" }
                }

                section(classes = "settings-group") {
                    div(classes = "settings-list") {
                        form(action = "/account/password", method = FormMethod.post, classes = "settings-form-block") {
                            attributes["novalidate"] = ""
                            hxPost = "/account/password"
                            hxTarget = "#password-error"
                            hxSwap = "outerHTML"
                            attributes["hx-disabled-elt"] = "find button"

                            label {
                                htmlFor = "current-password"
                                +"当前密码"
                            }
                            input(type = InputType.password, name = "currentPassword", classes = "app-input") {
                                id = "current-password"
                                placeholder = "请输入当前密码"
                                autoComplete = "current-password"
                                autoFocus = true
                                required = true
                            }

                            label {
                                htmlFor = "new-password"
                                +"新密码"
                            }
                            input(type = InputType.password, name = "newPassword", classes = "app-input") {
                                id = "new-password"
                                placeholder = "请设置新密码"
                                autoComplete = "new-password"
                                required = true
                            }

                            label {
                                htmlFor = "confirm-password"
                                +"确认新密码"
                            }
                            input(type = InputType.password, name = "confirmPassword", classes = "app-input") {
                                id = "confirm-password"
                                placeholder = "请再次输入新密码"
                                autoComplete = "new-password"
                                required = true
                            }

                            primaryButton(label = "保存新密码", type = ButtonType.submit, extraClasses = "auth-submit")
                        }
                    }
                    p(classes = "app-error") {
                        id = "password-error"
                    }
                    if (emailVerified) {
                        p(classes = "settings-row-desc") {
                            +"忘记当前密码？"
                            a(href = "/password/reset") { +"通过已认证邮箱重置" }
                        }
                    }
                }
            }
        }
    }
}

suspend fun CallContext.authEmailPage(
    email: String? = null,
    emailVerified: Boolean = false,
) {
    respondHtml(status = HttpStatusCode.OK) {
        authHead("邮箱认证 - Kio Auth")
        body(classes = "settings-page") {
            main(classes = "settings-container") {
                header(classes = "settings-header") {
                    a(href = "/account", classes = "settings-back-link") { +"← 返回账号管理" }
                    h1 { +"邮箱认证" }
                    p(classes = "settings-subtitle") {
                        if (email.isNullOrBlank()) {
                            +"绑定并验证你的邮箱，用于账号安全与找回密码"
                        } else if (emailVerified) {
                            +"当前绑定邮箱：$email（已认证）"
                        } else {
                            +"当前绑定邮箱：$email（未认证）"
                        }
                    }
                }

                section(classes = "settings-group") {
                    div(classes = "settings-list") {
                        id = "email-code-form"
                        form(action = "/account/email/send", method = FormMethod.post, classes = "settings-form-block") {
                            attributes["novalidate"] = ""
                            hxPost = "/account/email/send"
                            hxTarget = "#email-verify-area"
                            hxSwap = "outerHTML"
                            attributes["hx-disabled-elt"] = "find button"
                            label {
                                htmlFor = "email"
                                +"邮箱地址"
                            }
                            div(classes = "settings-input-row") {
                                input(type = InputType.email, name = "email", classes = "app-input settings-inline-input") {
                                    id = "email"
                                    value = email.orEmpty()
                                    placeholder = "name@example.com"
                                    autoFocus = true
                                    required = true
                                }
                                secondaryButton(label = "发送验证码", type = ButtonType.submit, extraClasses = "settings-action-btn")
                            }
                        }
                    }
                    p(classes = "app-error") {
                        id = "email-verify-area"
                    }
                }
            }
        }
    }
}

fun TagConsumer<*>.emailCodeVerifyForm(
    email: String,
    hint: String,
) {
    div(classes = "settings-list") {
        id = "email-code-form"
        attributes["hx-swap-oob"] = "true"
        form(action = "/account/email/verify", method = FormMethod.post, classes = "settings-form-block") {
            attributes["novalidate"] = ""
            hxPost = "/account/email/verify"
            hxTarget = "#email-verify-area"
            hxSwap = "outerHTML"
            attributes["hx-disabled-elt"] = "find button"
            input(type = InputType.hidden, name = "email") {
                value = email
            }
            label {
                htmlFor = "email-code"
                +"验证码"
            }
            p(classes = "settings-success") {
                +hint
            }
            div(classes = "settings-input-row") {
                input(type = InputType.text, name = "code", classes = "app-input settings-inline-input") {
                    id = "email-code"
                    placeholder = "请输入 6 位验证码"
                    maxLength = "6"
                    autoComplete = "one-time-code"
                    required = true
                }
                secondaryButton(label = "验证并绑定", type = ButtonType.submit, extraClasses = "settings-action-btn")
            }
        }
    }
}

suspend fun CallContext.authPasskeyPage(
    passkeys: List<PasskeyCredential>,
) {
    respondHtml(status = HttpStatusCode.OK) {
        authHead("Passkey 管理 - Kio Auth")
        body(classes = "settings-page") {
            main(classes = "settings-container") {
                header(classes = "settings-header") {
                    a(href = "/account", classes = "settings-back-link") { +"← 返回账号管理" }
                    h1 { +"Passkey" }
                    p(classes = "settings-subtitle") {
                        +"使用设备生物识别或安全密钥快速登录，无需输入密码"
                    }
                }

                section(classes = "settings-group") {
                    div(classes = "settings-list") {
                        div(classes = "settings-row settings-row-add") {
                            input(type = InputType.text, classes = "app-input settings-inline-input") {
                                id = "passkey-label"
                                placeholder = "Passkey 名称（可选）"
                                maxLength = "64"
                            }
                            secondaryButton(label = "添加 Passkey", extraClasses = "settings-action-btn") {
                                id = "passkey-add-btn"
                                attributes["onclick"] = "window.registerPasskey()"
                            }
                        }
                        div {
                            id = "passkey-list-items"
                            passkeyListItems(passkeys)
                        }
                    }
                    p(classes = "app-error") { id = "passkey-manage-error" }
                }
            }
        }
    }
}

fun TagConsumer<*>.passkeyListItems(passkeys: List<PasskeyCredential>) {
    if (passkeys.isEmpty()) {
        div(classes = "settings-row") {
            span(classes = "settings-row-desc") { +"暂无已注册的 Passkey" }
        }
        return
    }
    for (pk in passkeys) {
        val metaParts = buildList {
            add("创建于 ${pk.createdAt.take(10)}")
            pk.lastUsedAt?.let { add("最近使用 ${it.take(10)}") }
        }
        div(classes = "settings-row") {
            div(classes = "settings-row-content") {
                span(classes = "settings-row-title") {
                    +(pk.label.ifBlank { "Passkey" })
                }
                span(classes = "settings-row-desc") {
                    +metaParts.joinToString(" · ")
                }
            }
            button(type = ButtonType.button, classes = "settings-danger-btn") {
                hxDelete = "/account/passkey/${pk.credentialId.encodeURLParameter()}"
                hxTarget = "#passkey-list-items"
                hxSwap = "innerHTML"
                hxConfirm = "确定要删除这个 Passkey 吗？"
                +"删除"
            }
        }
    }
}

private fun TagConsumer<*>.authHead(titleText: String) {
    kioHead(
        title = titleText,
        scripts = listOf("/static/dependencies/htmx-core/htmx.min.js"),
        deferScripts = listOf("/static/app/app.js"),
    )
}
