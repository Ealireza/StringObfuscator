plugins {
    id("com.android.library")
    id("maven-publish")
}

android {
    namespace = "com.obfuscate.runtime"
    compileSdk = 37
    compileSdkMinor = 2

    defaultConfig {
        minSdk = 21
        aarMetadata.minCompileSdk = 21 // no newer API is used: do not force our compileSdk on apps
        consumerProguardFiles("consumer-rules.pro")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    // The decoder has no Android code: the plugin's tests run the same file on the JVM.
    sourceSets["main"].kotlin.directories.add("src/decoder/kotlin")

    publishing {
        singleVariant("release") { withSourcesJar() }
    }
}

publishing {
    publications {
        create<MavenPublication>("release") {
            artifactId = "stringobfuscator-runtime"
            afterEvaluate { from(components["release"]) }
        }
    }
}
