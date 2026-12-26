package kio.chat.page

import kio.chat.util.Config
import kio.http.CallContext
import kio.http.respondHtml
import kio.shared.kioHead
import kotlinx.html.*

suspend fun CallContext.chatDownloadPage() {
    val version = Config.ANDROID_APP_VERSION
    respondHtml {
        kioHead(
            title = "下载 Kio Chat",
            stylesheets = listOf(Config.APP_CSS),
        )
        body(classes = "app-center-page") {
            main(classes = "app-card download-card") {
                div(classes = "download-badge") { +"Android 客户端" }
                h1(classes = "download-title") { +"Kio Chat" }
                p(classes = "download-subtitle") { +"实时聊天、语音通话与通行密钥登录" }
                div(classes = "download-meta") {
                    span { +"版本 v${version.versionName}" }
                    span(classes = "download-meta-dot") { +"·" }
                    span { +"Build ${version.versionCode}" }
                }
                div(classes = "download-actions") {
                    a(href = Config.ANDROID_APK_URL, classes = "btn-primary download-btn") {
                        attributes["download"] = "kio-chat.apk"
                        +"下载 APK"
                    }
                    a(href = "/", classes = "btn-secondary download-btn") {
                        +"打开网页版"
                    }
                }
                p(classes = "download-note") {
                    +"安装提示：如系统提示“未知来源应用”，请授权浏览器安装权限后继续。"
                }
            }
        }
    }
}
