plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.serialization)
}

kotlin {
    jvm {
        mainRun {
            mainClass.set("kio.auth.ApplicationKt")
        }
    }

    linuxX64 {
        binaries {
            executable {
                entryPoint = "main"
            }
        }
    }

    sourceSets {
        compilerOptions {
            freeCompilerArgs.set(listOf("-Xcontext-parameters"))
        }
        commonMain.dependencies {
            implementation(project(":shared"))
            implementation(project(":kio-auth:sdk"))
            implementation(libs.kio.http)
            implementation(libs.kio.compression)
            implementation(libs.hash.sha2)
            implementation(libs.kio.tls)
            implementation(libs.kio.postgres.connection)
            implementation(libs.kio.io)
        }
        jvmMain.dependencies {
            implementation(libs.kio.poller.select)
        }
        linuxMain.dependencies {
            implementation(libs.kio.poller.uring)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
        }
    }
}

tasks.register<Sync>("prepareKauthDist") {
    dependsOn("linkReleaseExecutableLinuxX64")

    val executableDir = layout.buildDirectory.dir("bin/linuxX64/releaseExecutable")
    val executable = executableDir.map { it.file("app.kexe") }

    doFirst {
        val file = executable.get().asFile
        if (!file.isFile) {
            throw GradleException("no executable: ${file.absolutePath}")
        }
    }

    from(executableDir) {
        include("app.kexe")
        rename("app.kexe", "kauth")
    }

    into(layout.buildDirectory.dir("dist/kauth"))
}
