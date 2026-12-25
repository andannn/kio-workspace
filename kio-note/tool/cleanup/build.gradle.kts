plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.serialization)
}

kotlin {
    jvm {
        mainRun {
            mainClass.set("MainKt")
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
        jvmMain.dependencies {
            implementation(libs.kio.poller.select)
        }
        linuxMain.dependencies {
            implementation(libs.kio.poller.uring)
        }
        commonMain.dependencies {
            implementation(project(":kio-note:shared"))
            implementation(libs.kio.postgres.connection)
            implementation(libs.kio.io)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
        }
    }
}

tasks.register<Sync>("prepareTrashCleanupTool") {
    dependsOn("linkReleaseExecutableLinuxX64")

    from(layout.buildDirectory.dir("bin/linuxX64/releaseExecutable")) {
        include("cleanup.kexe")
        rename("cleanup.kexe", "knote_trash_cleanup")
    }

    into(layout.buildDirectory.dir("dist/knote"))
}
