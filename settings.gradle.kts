rootProject.name = "kio-workspace"

pluginManagement {
    repositories {
        google {
            mavenContent {
                includeGroupAndSubgroups("androidx")
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        google {
            mavenContent {
                includeGroupAndSubgroups("androidx")
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
            }
        }
        mavenLocal()
        mavenCentral()
    }
}

include(":shared")

include(":kio-note:app")
include(":kio-note:common")
include(":kio-note:tool:cleanup")
include(":kio-note:tool:migration")

include(":kio-auth:sdk")
include(":kio-auth:app")
include(":kio-auth:migration")