pluginManagement {
    includeBuild("build-logic")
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

rootProject.name = "SimpleGallery"

include(":app")
include(":gallery")
include(":slideshow-player")
include(":slideshow-core")
include(":media")
include(":playlist")
include(":ui")
include(":infra")
