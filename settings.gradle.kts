pluginManagement {
    includeBuild("bytecode-plugin") // the sample applies the plugin from source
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

rootProject.name = "StringObfuscator"

include(":annotation")
include(":processor")
include(":runtime")
include(":sample")
