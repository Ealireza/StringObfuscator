import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinVersion

plugins {
    kotlin("jvm") version "2.5.0"
    `java-gradle-plugin`
    `maven-publish`
}

// An included build does not see the properties of the root build.
group = "io.github.ealireza.stringobfuscator"
version = providers.fileContents(layout.projectDirectory.file("../gradle.properties")).asText
    .map { Properties().apply { load(it.reader()) }.getProperty("VERSION") }.get()

dependencies {
    // Supplied by the Android Gradle Plugin of the app. A real dependency would put this version before the app's.
    compileOnly("com.android.tools.build:gradle-api:9.5.3")
    compileOnly("org.ow2.asm:asm-tree:9.9")

    testImplementation(kotlin("test-junit"))
    testImplementation("com.android.tools.build:gradle-api:9.5.3")
    testImplementation("org.ow2.asm:asm-tree:9.9")
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
    withSourcesJar()
}

kotlin {
    sourceSets["main"].kotlin.srcDir("../cipher/kotlin")
    sourceSets["test"].kotlin.srcDir("../runtime/src/decoder/kotlin")
    compilerOptions.jvmTarget = JvmTarget.JVM_17
}

// Build scripts are compiled by the Kotlin inside Gradle, which is older than ours.
tasks.compileKotlin {
    compilerOptions {
        languageVersion = KotlinVersion.KOTLIN_2_3
        apiVersion = KotlinVersion.KOTLIN_2_3
    }
}

gradlePlugin {
    plugins {
        create("stringEncrypt") {
            id = "com.obfuscate.string-encrypt"
            implementationClass = "com.obfuscate.plugin.StringEncryptPlugin"
            displayName = "String Encrypt Plugin"
            description = "Encrypts string literals in the bytecode of an Android app"
        }
    }
}

publishing {
    publications.withType<MavenPublication>().configureEach {
        if (name == "pluginMaven") artifactId = "stringobfuscator-plugin"
    }
    repositories {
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
