rootProject.name = "kio-workspace"

pluginManagement {
    repositories {
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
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

include(":kio-chat:web:app")
include(":kio-chat:web:db:schema")
include(":kio-chat:web:db:migration")