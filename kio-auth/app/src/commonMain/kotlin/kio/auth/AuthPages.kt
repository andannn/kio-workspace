package kio.auth

import io.ktor.http.HttpStatusCode
import io.ktor.http.encodeURLParameter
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

private fun TagConsumer<*>.authHead(titleText: String) {
    kioHead(
        title = titleText,
        deferScripts = listOf("/static/app/app.js"),
    )
}
