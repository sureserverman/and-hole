pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "and-hole"

include(":app")
include(":core:designsystem")
include(":core:dns")
include(":core:filter")
include(":core:upstream")
include(":data")
include(":feature:home")
include(":feature:lists")
include(":feature:rules")
include(":feature:logs")
include(":feature:settings")
