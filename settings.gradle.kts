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

rootProject.name = "BibleApp"
include(":app", ":feature", ":core:domain", ":core:data", ":core:designsystem", ":core:ai", ":core:ui")
include(":feature:settings", ":feature:plans", ":feature:reader", ":feature:search", ":feature:library", ":feature:onboarding", ":feature:widget", ":feature:assistant")

