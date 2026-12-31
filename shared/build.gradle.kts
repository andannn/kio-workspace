import java.io.StringReader
import java.util.Properties

plugins {
    alias(libs.plugins.kotlinMultiplatform)
}

kotlin {
    jvm()
    linuxX64()

    sourceSets {
        commonMain {
            kotlin.srcDir(layout.buildDirectory.dir("generated/appConfig"))
            dependencies {
                api(libs.kio.http)
                api(libs.kio.tls)
                api(libs.kio.postgres.connection)
                api(libs.kio.io)
                api(libs.kotlinx.serialization.json)
                implementation(libs.hash.sha2)
            }
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
        }
    }
}

val localProps = providers.fileContents(
    rootProject.layout.projectDirectory.file("local.properties")
).asText.map { content ->
    Properties().apply { load(StringReader(content)) }
}

fun propOrDefault(key: String, default: String): Provider<String> =
    providers.gradleProperty(key)
        .orElse(localProps.map { it.getProperty(key) })
        .orElse(default)

val dataSourceProp = propOrDefault("kio.dataSource", "PRODUCTION")
val noteHostProp = propOrDefault("kio.note.host", "127.0.0.1")
val notePortProp = propOrDefault("kio.note.port", "8080")
val authHostProp = propOrDefault("kio.auth.host", "127.0.0.1")
val authPublicPortProp = propOrDefault("kio.auth.publicPort", "8081")
val authInternalPortProp = propOrDefault("kio.auth.internalPort", "8082")
val chatHostProp = propOrDefault("kio.chat.host", "127.0.0.1")
val chatPortProp = propOrDefault("kio.chat.port", "7879")
val drawHostProp = propOrDefault("kio.draw.host", "127.0.0.1")
val drawPortProp = propOrDefault("kio.draw.port", "8083")

val generateAppConfig by tasks.registering {
    val outputDir = layout.buildDirectory.dir("generated/appConfig")
    val ds = dataSourceProp
    val nh = noteHostProp
    val np = notePortProp
    val ah = authHostProp
    val ap = authPublicPortProp
    val ai = authInternalPortProp
    val ch = chatHostProp
    val cp = chatPortProp
    val dh = drawHostProp
    val dp = drawPortProp
    inputs.property("dataSource", ds)
    inputs.property("noteHost", nh)
    inputs.property("notePort", np)
    inputs.property("authHost", ah)
    inputs.property("authPublicPort", ap)
    inputs.property("authInternalPort", ai)
    inputs.property("chatHost", ch)
    inputs.property("chatPort", cp)
    inputs.property("drawHost", dh)
    inputs.property("drawPort", dp)
    outputs.dir(outputDir)
    doLast {
        val file = outputDir.get().file("kio/shared/AppConfig.kt").asFile
        file.parentFile.mkdirs()
        file.writeText(
            """
            package kio.shared

            const val KIO_DATA_SOURCE = "${ds.get()}"
            const val KIO_NOTE_HOST = "${nh.get()}"
            const val KIO_NOTE_PORT = ${np.get().toInt()}
            const val KIO_AUTH_HOST = "${ah.get()}"
            const val KIO_AUTH_PUBLIC_PORT = ${ap.get().toInt()}
            const val KIO_AUTH_INTERNAL_PORT = ${ai.get().toInt()}
            const val KIO_CHAT_HOST = "${ch.get()}"
            const val KIO_CHAT_PORT = ${cp.get().toInt()}
            const val KIO_DRAW_HOST = "${dh.get()}"
            const val KIO_DRAW_PORT = ${dp.get().toInt()}
            """.trimIndent() + "\n"
        )
    }
}

tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompilationTask<*>>().configureEach {
    dependsOn(generateAppConfig)
}
