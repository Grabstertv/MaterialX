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

rootProject.name = "MaterialX"
include(":app")
include(":core:model")
include(":core:network")
include(":core:adblock")
include(":core:designsystem")
include(":core:slop")
include(":baselineprofile")
