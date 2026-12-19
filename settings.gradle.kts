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

rootProject.name = "BalanceManager"

include(":app")
include(":core:model")
include(":core:common")
include(":core:designsystem")
include(":core:database")
include(":core:datastore")
include(":core:data")
include(":core:backup")
include(":feature:home")
include(":feature:transaction")
include(":feature:history")
include(":feature:insights")
include(":feature:accounts")
include(":feature:catalog")
include(":feature:settings")
include(":feature:recurring")
include(":feature:loans")
include(":feature:confirm")
include(":feature:onboarding")
include(":feature:tour")
include(":feature:receipts")
include(":widget")
include(":importer:moneymanager")
