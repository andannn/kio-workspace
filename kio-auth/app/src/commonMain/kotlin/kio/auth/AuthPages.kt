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
        body {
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
        body {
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
        title { +titleText }
        style {
            unsafe {
                +"""
                * { box-sizing: border-box; }
                body {
                  margin: 0; min-height: 100vh; display: flex; align-items: center; justify-content: center;
                  font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", sans-serif;
                  background: #f6f7f9; color: #1f2937;
                }
                .auth-card {
                  width: 100%; max-width: 380px; background: #fff; padding: 32px;
                  border-radius: 12px; box-shadow: 0 4px 20px rgba(0,0,0,0.06);
                }
                h1 { margin: 0 0 6px; font-size: 22px; }
                .subtitle { margin: 0 0 20px; color: #6b7280; font-size: 14px; }
                label { display: block; margin: 12px 0 6px; font-size: 13px; font-weight: 500; }
                input[type=text], input[type=password] {
                  width: 100%; padding: 10px 12px; border: 1px solid #d1d5db; border-radius: 8px;
                  font-size: 14px;
                }
                button {
                  width: 100%; margin-top: 20px; padding: 10px 14px; border: 0; border-radius: 8px;
                  background: #111827; color: #fff; font-size: 14px; font-weight: 500; cursor: pointer;
                }
                .error {
                  padding: 10px 12px; border-radius: 8px; background: #fef2f2; color: #b91c1c;
                  font-size: 13px; margin: 0 0 12px;
                }
                .footer { margin: 18px 0 0; text-align: center; font-size: 13px; color: #6b7280; }
                .footer a { color: #111827; text-decoration: none; font-weight: 500; }
                """.trimIndent()
            }
        }
    }
}
