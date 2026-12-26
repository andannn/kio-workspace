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

include(":kio-chat:android")
include(":kio-chat:web:app")
include(":kio-chat:web:db:schema")
include(":kio-chat:web:db:migration")
include(":kio-chat:domain")

include(":kio-draw:common")
include(":kio-draw:app")
include(":kio-draw:migration")