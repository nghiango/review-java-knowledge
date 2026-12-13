pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        mavenCentral()
    }
}

rootProject.name = "lab-track-ai-apps"

includeBuild("build-logic")
include("test-support")
include("modules:40-llm-integration")
include("modules:41-embeddings")
include("modules:42-rag")
include("modules:43-tool-calling")
