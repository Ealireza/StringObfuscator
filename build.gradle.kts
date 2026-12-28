plugins {
    kotlin("jvm") version "2.5.0" apply false
    id("com.google.devtools.ksp") version "2.3.16" apply false
    id("com.android.application") version "9.5.3" apply false
    id("com.android.library") version "9.5.3" apply false
}

subprojects {
    group = "io.github.ealireza.stringobfuscator"
    version = providers.gradleProperty("VERSION").get()

    plugins.withId("maven-publish") {
        extensions.configure<PublishingExtension> {
            repositories {
                // CI: GITHUB_ACTOR / GITHUB_TOKEN. Local: gpr.user / gpr.key in ~/.gradle/gradle.properties.
                maven {
                    name = "GitHubPackages"
                    url = uri("https://maven.pkg.github.com/Ealireza/StringObfuscator")
                    credentials {
                        username = providers.environmentVariable("GITHUB_ACTOR")
                            .orElse(providers.gradleProperty("gpr.user")).orNull
                        password = providers.environmentVariable("GITHUB_TOKEN")
                            .orElse(providers.gradleProperty("gpr.key")).orNull
                    }
                }
            }
        }
    }
}
