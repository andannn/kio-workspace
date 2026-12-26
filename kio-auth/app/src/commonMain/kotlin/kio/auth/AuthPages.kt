package kio.auth

import io.ktor.http.HttpStatusCode
import io.ktor.http.encodeURLParameter
import kio.http.CallContext
import kio.http.respondHtml
import kotlinx.html.*

suspend fun CallContext.authLoginPage(
    redirect: String? = null,
    error: String? = null,
    status: HttpStatusCode = HttpStatusCode.OK,
) {
    respondHtml(status = status) {
        authHead("Sign in - Kio Auth")
        body(classes = "auth-body") {
            main(classes = "auth-card") {
                h1 { +"Sign in" }
                p(classes = "subtitle") { +"Sign in with your Kio account" }

                if (!error.isNullOrBlank()) {
                    p(classes = "error") { +error }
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
                    input(type = InputType.text, name = "username") {
                        id = "username"
                        autoComplete = "username"
                        autoFocus = true
                        required = true
                    }

                    label {
                        htmlFor = "password"
                        +"Password"
                    }
                    input(type = InputType.password, name = "password") {
                        id = "password"
                        autoComplete = "current-password"
                        required = true
                    }

                    button(type = ButtonType.submit) { +"Sign in" }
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
        body(classes = "auth-body") {
            main(classes = "auth-card") {
                h1 { +"Create account" }
                p(classes = "subtitle") { +"Create a Kio account" }

                if (!error.isNullOrBlank()) {
                    p(classes = "error") { +error }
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
                    input(type = InputType.text, name = "username") {
                        id = "username"
                        autoComplete = "username"
                        autoFocus = true
                        required = true
                    }

                    label {
                        htmlFor = "nickname"
                        +"Nickname (optional)"
                    }
                    input(type = InputType.text, name = "nickname") {
                        id = "nickname"
                        autoComplete = "nickname"
                    }

                    label {
                        htmlFor = "password"
                        +"Password"
                    }
                    input(type = InputType.password, name = "password") {
                        id = "password"
                        autoComplete = "new-password"
                        required = true
                    }

                    label {
                        htmlFor = "confirmPassword"
                        +"Confirm password"
                    }
                    input(type = InputType.password, name = "confirmPassword") {
                        id = "confirmPassword"
                        autoComplete = "new-password"
                        required = true
                    }

                    button(type = ButtonType.submit) { +"Create account" }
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
    head {
        meta(charset = "utf-8")
        meta(name = "viewport", content = "width=device-width, initial-scale=1")
        link(rel = "stylesheet", href = "/static/shared/base.css")
        link(rel = "stylesheet", href = "/static/app/app.css")
        title { +titleText }
    }
}
