pluginManagement {
    repositories {
        // These Compose plugin artifacts are published to Maven Central.
        // Skip unrelated repositories for these coordinates.
        exclusiveContent {
            forRepository { mavenCentral { name = "ComposePluginCentral" } }
            filter {
                includeModule("org.jetbrains.kotlin.plugin.compose", "org.jetbrains.kotlin.plugin.compose.gradle.plugin")
                includeModule("org.jetbrains.kotlin", "compose-compiler-gradle-plugin")
            }
        }
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories { google(); mavenCentral() }
}
rootProject.name = "myjournal"
include(":app")
