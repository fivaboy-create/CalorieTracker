pluginManagement {
    repositories {
        google { content { includeGroupByRegex("com\\.android.*"); includeGroupByRegex("androidx.*"); includeGroup("com.google.testing.platform") } }
        if (System.getenv("TRACKER_MIRROR") == "1") maven("https://maven.aliyun.com/repository/public")
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google { content { includeGroupByRegex("com\\.android.*"); includeGroupByRegex("androidx.*"); includeGroup("com.google.testing.platform"); includeGroup("com.google.android.material") } }
        if (System.getenv("TRACKER_MIRROR") == "1") maven("https://maven.aliyun.com/repository/public")
        mavenCentral()
    }
}
rootProject.name = "CalorieTracker"
include(":app")
