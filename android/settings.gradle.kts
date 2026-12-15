pluginManagement {
    includeBuild("build-logic")
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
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

rootProject.name = "5e.app"

include(":app")
include(":core:model")
include(":core:rules")
include(":core:data")
include(":core:render")
include(":core:ui")
include(":core:sheet")
include(":feature:search")
include(":feature:browse")
include(":feature:detail")
include(":feature:favorites")
include(":feature:characters")
include(":feature:settings")
include(":baselineprofile")
