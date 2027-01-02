pluginManagement {
    repositories {
        val mirror = System.getenv("MAVEN_MIRROR_URL").orEmpty()
        if (mirror.isNotBlank()) {
            maven { url = uri(mirror) }
        }
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        val mirror = System.getenv("MAVEN_MIRROR_URL").orEmpty()
        if (mirror.isNotBlank()) {
            maven { url = uri(mirror) }
        }
        google()
        mavenCentral()
    }
}

rootProject.name = "NetKeeper"
include(":app")
