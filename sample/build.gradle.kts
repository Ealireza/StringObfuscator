import com.obfuscate.plugin.EncryptMode

plugins {
    id("com.android.application") // Kotlin is built into AGP 9
    id("com.google.devtools.ksp")
    id("com.obfuscate.string-encrypt")
}

android {
    namespace = "com.obfuscate.sample"
    compileSdk = 37
    compileSdkMinor = 2

    defaultConfig {
        applicationId = "com.obfuscate.sample"
        minSdk = 21
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Demo only: makes the release APK installable. Never sign a real release with the debug key.
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

stringEncrypt {
    mode = EncryptMode.SELECTED_ONLY // classes with @StringObfuscate, and:
    // A const val is copied into the classes that use it, so they have to be selected too.
    includeClasses = listOf("com.obfuscate.sample.MainActivity")
}

dependencies {
    implementation(project(":annotation"))
    implementation(project(":runtime"))
    ksp(project(":processor"))

    implementation("androidx.appcompat:appcompat:1.7.1")
}
