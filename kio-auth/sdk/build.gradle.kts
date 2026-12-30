plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.serialization)
}

kotlin {
    jvm()
    linuxX64()

    sourceSets {
        compilerOptions {
            freeCompilerArgs.set(listOf("-Xcontext-parameters"))
        }
        jvmMain.dependencies {
            implementation(libs.kio.poller.select)
        }
        linuxMain.dependencies {
            implementation(libs.kio.poller.uring)
        }
        commonMain.dependencies {
            implementation(project(":shared"))
            api(libs.kio.http)
            api(libs.kio.io)
            implementation(libs.kio.http.client)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
        }
    }
}
