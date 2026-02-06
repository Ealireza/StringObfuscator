# Getting Started with String Obfuscator

This guide walks you through setting up string obfuscation in your Android project.

---

## Installation

### 1. Add Repositories

In `settings.gradle.kts`:

```kotlin
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        maven { url = uri("https://jitpack.io") }
    }
}
```

### 2. Add KSP Plugin

In root `build.gradle.kts`:

```kotlin
plugins {
    id("com.google.devtools.ksp") version "2.0.21-1.0.25" apply false
}
```

### 3. Add Dependencies

In your app's `build.gradle.kts`:

```kotlin
plugins {
    id("com.android.application")
    kotlin("android")
    id("com.google.devtools.ksp")
}

dependencies {
    // Annotation
    implementation("com.github.Ealireza.StringObfuscator:stringobfuscator-annotation:v0.0.3")
    
    // Runtime (deobfuscation + StringRegistry)
    implementation("com.github.Ealireza.StringObfuscator:stringobfuscator-runtime:v0.0.3")
    
    // KSP Processor
    ksp("com.github.Ealireza.StringObfuscator:stringobfuscator-processor:v0.0.3")
}
```

---

## Choose Your Protection Layer

### Layer 1: KSP Annotation (Properties Only)

Best for config objects with string constants.

```kotlin
@StringObfuscate
object ApiConfig {
    const val API_KEY = "secret_key_here"
    const val BASE_URL = "https://api.example.com"
}

// Usage (after build):
val key = ApiConfigObfuscated.getApiKey()
```

### Layer 2: StringRegistry (Inline Strings)

Best for strings used inside method bodies.

```kotlin
// In Application.onCreate():
StringRegistry.init(this)
StringRegistry.register("key", "secret_value")

// Anywhere in code:
val secret = S["key"]
```

### Layer 3: Bytecode Plugin (Automatic)

Best for complete protection with zero code changes.

```kotlin
plugins {
    id("com.obfuscate.string-encrypt")
}

stringEncrypt {
    enabled = true
}
```

---

## Full Setup Example

### 1. Create Application Class

```kotlin
class MyApp : Application() {
    override fun onCreate() {
        super.onCreate()
        
        // Initialize StringRegistry
        StringRegistry.init(this)
        
        // Register inline secrets
        StringRegistry.registerAll(
            "api_key" to "your_secret_key",
            "base_url" to "https://api.example.com"
        )
    }
}
```

### 2. Register in AndroidManifest.xml

```xml
<application
    android:name=".MyApp"
    ...>
```

### 3. Create Config Object

```kotlin
@StringObfuscate
object Config {
    const val ANALYTICS_KEY = "analytics_key_here"
    const val FIREBASE_KEY = "firebase_key_here"
}
```

### 4. Use in Your Code

```kotlin
class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Layer 1: From annotated object
        val analyticsKey = ConfigObfuscated.getAnalyticsKey()
        
        // Layer 2: From registry
        val apiKey = S["api_key"]
        
        // Layer 3: Automatic (no changes needed)
        val inlineString = "This is auto-encrypted in release builds"
    }
}
```

### 5. Build and Verify

```bash
# Build release APK
./gradlew assembleRelease

# Decompile to verify
jadx app-release.apk

# Search for your secrets - they should NOT appear!
```

---

## Troubleshooting

### "StringRegistry not initialized"

Make sure to call `StringRegistry.init(context)` in your Application class before accessing any strings.

### "Unknown key 'xyz'"

The key hasn't been registered. Check that you call `S.register("key", "value")` before accessing it.

### Generated class not found

1. Rebuild the project: `./gradlew clean build`
2. Check that KSP is properly configured
3. Look in `build/generated/ksp/` for generated files

---

## Next Steps

- Read the [Usage Examples](docs/USAGE_EXAMPLE.md) for more patterns
- Check [Security Guide](SECURITY.md) for best practices
- See [Quick Reference](QUICK_REFERENCE.md) for API cheatsheet
