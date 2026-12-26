package kio.auth

import io.ktor.http.HttpStatusCode
import io.ktor.http.encodeURLParameter
import kio.auth.sdk.AuthUser
import kio.http.CallContext
import kio.http.respondHtml
import kio.shared.kioHead
import kio.shared.primaryButton
import kio.shared.secondaryButton
import kotlinx.html.*

suspend fun CallContext.authLoginPage(
    redirect: String? = null,
    error: String? = null,
    status: HttpStatusCode = HttpStatusCode.OK,
) {
    respondHtml(status = status) {
        authHead("Sign in - Kio Auth")
        body(classes = "app-center-page") {
            main(classes = "app-card auth-card") {
                h1 { +"Sign in" }
                p(classes = "subtitle") { +"Sign in with your Kio account" }

                if (!error.isNullOrBlank()) {
                    p(classes = "app-error") { +error }
                }

                form(action = "/login", method = FormMethod.post) {
                    if (!redirect.isNullOrBlank()) {
                        input(type = InputType.hidden, name = "redirect") {
                            value = redirect
                        }
                    }

                    label {
                        htmlFor = "username"
                        +"Username"
                    }
                    input(type = InputType.text, name = "username", classes = "app-input") {
                        id = "username"
                        placeholder = "Enter your username"
                        autoComplete = "username"
                        autoFocus = true
                        required = true
                    }

                    label {
                        htmlFor = "password"
                        +"Password"
                    }
                    input(type = InputType.password, name = "password", classes = "app-input") {
                        id = "password"
                        placeholder = "Enter your password"
                        autoComplete = "current-password"
                        required = true
                    }

                    primaryButton(label = "Sign in", type = ButtonType.submit, extraClasses = "auth-submit")
                }

                div(classes = "auth-divider") {
                    span { +"or" }
                }

                p(classes = "app-error") { id = "passkey-login-error" }
                secondaryButton(label = "Sign in with Passkey", extraClasses = "passkey-button") {
                    id = "passkey-login-btn"
                    attributes["onclick"] = "window.loginWithPasskey()"
                }

                val registerHref = if (redirect.isNullOrBlank()) {
                    "/register"
                } else {
                    "/register?redirect=${redirect.encodeURLParameter()}"
                }
                p(classes = "footer") {
                    +"Don't have an account? "
                    a(href = registerHref) { +"Create account" }
                }
            }
        }
    }
}

suspend fun CallContext.authRegisterPage(
    redirect: String? = null,
    error: String? = null,
    status: HttpStatusCode = HttpStatusCode.OK,
) {
    respondHtml(status = status) {
        authHead("Create account - Kio Auth")
        body(classes = "app-center-page") {
            main(classes = "app-card auth-card") {
                h1 { +"Create account" }
                p(classes = "subtitle") { +"Create a Kio account" }

                if (!error.isNullOrBlank()) {
                    p(classes = "app-error") { +error }
                }

                form(action = "/register", method = FormMethod.post) {
                    if (!redirect.isNullOrBlank()) {
                        input(type = InputType.hidden, name = "redirect") {
                            value = redirect
                        }
                    }

                    label {
                        htmlFor = "username"
                        +"Username"
                    }
                    input(type = InputType.text, name = "username", classes = "app-input") {
                        id = "username"
                        placeholder = "Choose a username"
                        autoComplete = "username"
                        autoFocus = true
                        required = true
                    }

                    label {
                        htmlFor = "nickname"
                        +"Nickname (optional)"
                    }
                    input(type = InputType.text, name = "nickname", classes = "app-input") {
                        id = "nickname"
                        placeholder = "Display name"
                        autoComplete = "nickname"
                    }

                    label {
                        htmlFor = "password"
                        +"Password"
                    }
                    input(type = InputType.password, name = "password", classes = "app-input") {
                        id = "password"
                        placeholder = "Create a password"
                        autoComplete = "new-password"
                        required = true
                    }

                    label {
                        htmlFor = "confirmPassword"
                        +"Confirm password"
                    }
                    input(type = InputType.password, name = "confirmPassword", classes = "app-input") {
                        id = "confirmPassword"
                        placeholder = "Re-enter your password"
                        autoComplete = "new-password"
                        required = true
                    }

                    primaryButton(label = "Create account", type = ButtonType.submit, extraClasses = "auth-submit")
                }

                val loginHref = if (redirect.isNullOrBlank()) {
                    "/login"
                } else {
                    "/login?redirect=${redirect.encodeURLParameter()}"
                }
                p(classes = "footer") {
                    +"Already have an account? "
                    a(href = loginHref) { +"Sign in" }
                }
            }
        }
    }
}

suspend fun CallContext.authAccountPage(
    user: AuthUser,
    passkeys: List<PasskeyCredentialEntity>,
) {
    respondHtml(status = HttpStatusCode.OK) {
        authHead("账号管理 - Kio Auth")
        body(classes = "settings-page") {
            main(classes = "settings-container") {
                header(classes = "settings-header") {
                    h1 { +"账号管理" }
                    p(classes = "settings-subtitle") { +"管理你的 Kio 账号" }
                }

                section(classes = "settings-group") {
                    h2(classes = "settings-group-title") { +"基本信息" }
                    div(classes = "settings-list") {
                        div(classes = "settings-row") {
                            div(classes = "settings-row-content") {
                                span(classes = "settings-row-title") { +"昵称" }
                            }
                            span(classes = "settings-row-value") { +user.nickname }
                        }
                        div(classes = "settings-row") {
                            div(classes = "settings-row-content") {
                                span(classes = "settings-row-title") { +"用户名" }
                            }
                            span(classes = "settings-row-value") { +"@${user.username}" }
                        }
                    }
                }

                section(classes = "settings-group") {
                    div(classes = "settings-group-header") {
                        h2(classes = "settings-group-title") { +"Passkey" }
                    }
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
                        if (passkeys.isEmpty()) {
                            div(classes = "settings-row") {
                                span(classes = "settings-row-desc") { +"暂无已注册的 Passkey" }
                            }
                        } else {
                            for (pk in passkeys) {
                                val metaParts = buildList {
                                    add("创建于 ${pk.createdAt.toString().take(10)}")
                                    pk.lastUsedAt?.let { add("最近使用 ${it.toString().take(10)}") }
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
                                    form(
                                        action = "/account/passkeys/${pk.credentialId.encodeURLParameter()}/delete",
                                        method = FormMethod.post,
                                    ) {
                                        button(type = ButtonType.submit, classes = "settings-danger-btn") {
                                            +"删除"
                                        }
                                    }
                                }
                            }
                        }
                    }
                    p(classes = "app-error") { id = "passkey-manage-error" }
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

private fun TagConsumer<*>.authHead(titleText: String) {
    kioHead(
        title = titleText,
        deferScripts = listOf("/static/app/app.js"),
    )
}
