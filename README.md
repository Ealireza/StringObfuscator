# String Obfuscator 🔒

[![JitPack](https://jitpack.io/v/Ealireza/StringObfuscator.svg)](https://jitpack.io/#Ealireza/StringObfuscator)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.0+-blue.svg)](https://kotlinlang.org)
[![Android](https://img.shields.io/badge/Android-5.0%2B-green.svg)](https://developer.android.com)
[![License](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

**Complete string obfuscation for Android/Kotlin with three layers of protection.**

Protect your sensitive strings (API keys, secrets, URLs) from reverse engineering!

---

## ✨ Three Layers of Protection

| Layer | Method | What It Protects | Effort |
|-------|--------|------------------|--------|
| 📦 **KSP Annotation** | `@StringObfuscate` | String properties (val/const val) | Easy |
| 📝 **StringRegistry** | `S["key"]` | Inline strings in methods | Easy |
| 🔒 **Bytecode Plugin** | Automatic | ALL strings in code | Zero |

```kotlin
// Layer 1: Properties
@StringObfuscate
object Secrets {
    const val API_KEY = "secret"  // ✅ Obfuscated
}

// Layer 2: Inline (manual)
openUrl(S["instagram_url"])  // ✅ Obfuscated

// Layer 3: Automatic
val x = "inline secret"  // ✅ Auto-encrypted by bytecode plugin
```

---

## 🚀 Quick Start

### Step 1: Add Dependencies

**In `settings.gradle.kts`:**
```kotlin
dependencyResolutionManagement {
    repositories {
        maven { url = uri("https://jitpack.io") }
    }
}
```

**In `app/build.gradle.kts`:**
```kotlin
plugins {
    id("com.android.application")
    kotlin("android")
    id("com.google.devtools.ksp")  // Required for Layer 1
}

dependencies {
    // Core (required)
    implementation("com.github.Ealireza.StringObfuscator:stringobfuscator-annotation:v0.0.4")
    implementation("com.github.Ealireza.StringObfuscator:stringobfuscator-runtime:v0.0.4")
    ksp("com.github.Ealireza.StringObfuscator:stringobfuscator-processor:v0.0.4")
    
    // Optional: Bytecode plugin for automatic obfuscation
    // id("com.obfuscate.string-encrypt")
}
```

### Step 2: Initialize (for Layer 2)

```kotlin
class MyApp : Application() {
    override fun onCreate() {
        super.onCreate()
        
        // Initialize StringRegistry
        StringRegistry.init(this)
        
        // Register your sensitive strings
        StringRegistry.registerAll(
            "api_key" to "your_secret_api_key",
            "base_url" to "https://api.example.com",
            "instagram" to "https://instagram.com/your_app"
        )
    }
}
```

### Step 3: Use Obfuscated Strings

```kotlin
// Layer 1: For properties
@StringObfuscate
object ApiConfig {
    const val API_KEY = "secret_key"
}
// After build: ApiConfigObfuscated.getApiKey()

// Layer 2: For inline strings
class MyActivity : AppCompatActivity() {
    fun onClick() {
        openUrl(S["instagram"])  // Encrypted!
    }
}
```

---

## 📦 Layer 1: KSP Annotation

Best for: **Configuration objects, constants, secrets**

```kotlin
import com.obfuscate.annotation.StringObfuscate

@StringObfuscate
object ApiConfig {
    const val API_KEY = "your_api_key_here"
    const val BASE_URL = "https://api.example.com"
    val endpoints = listOf("/users", "/posts", "/auth")
}

// After build, use:
val key = ApiConfigObfuscated.getApiKey()
val url = ApiConfigObfuscated.getBaseUrl()
val endpoints = ApiConfigObfuscated.getEndpoints()
```

### Supported Types

| Type | Example |
|------|---------|
| `const val` | `const val KEY = "value"` |
| `val` | `val key = "value"` |
| `Array<String>` | `val arr = arrayOf("a", "b")` |
| `List<String>` | `val list = listOf("a", "b")` |
| `Set<String>` | `val set = setOf("a", "b")` |

---

## 📝 Layer 2: StringRegistry

Best for: **Inline strings in methods, dynamic usage**

```kotlin
// Register in Application.onCreate()
StringRegistry.init(this)
StringRegistry.register("secret", "my_secret_value")

// Use anywhere with S["key"]
class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        val secret = S["secret"]  // Decrypted at runtime
        openUrl(S["instagram_url"])
    }
}
```

### API Reference

```kotlin
// Initialize (required once)
StringRegistry.init(context)

// Register strings
S.register("key", "value")
S.registerAll("k1" to "v1", "k2" to "v2")

// Retrieve
val value = S["key"]
val value = S.getOrDefault("key", "default")

// Utilities
S.contains("key")  // Check existence
S.keys()           // Get all keys
S.clear()          // Clear all (for testing)
```

---

## 🔒 Layer 3: Bytecode Plugin

Best for: **Automatic protection of ALL strings**

Add to `app/build.gradle.kts`:

```kotlin
plugins {
    id("com.obfuscate.string-encrypt")
}

stringEncrypt {
    enabled = true
    applyToDebug = false  // Only release builds
    minStringLength = 4
    excludePackages = listOf("android.", "kotlin.")
}
```

**That's it!** All strings in your code are automatically encrypted in release builds.

---

## 📁 Project Structure

```
StringObfuscator/
├── annotation/        # @StringObfuscate annotation
├── processor/         # KSP processor (Layer 1)
├── runtime/           # Deobfuscation + StringRegistry (Layer 2)
├── bytecode-plugin/   # Gradle plugin (Layer 3)
└── sample/            # Demo app
```

---

## 🔒 Security

### ✅ Protects Against

- String extraction (`strings` command)
- APK decompilation (jadx, apktool)
- Static analysis
- Memory dumps (strings not in plain text)

### ❌ Doesn't Protect Against

- Runtime debugging with breakpoints
- Root access with memory inspection
- Determined attackers with time

### Best Practices

1. Use **all three layers** for maximum protection
2. Enable **ProGuard/R8** for code minification
3. **Never** hardcode ultra-sensitive secrets (use remote config)
4. Combine with **certificate pinning** and **integrity checks**

---

## 🛠️ Build & Development

```bash
# Build all modules
./gradlew build

# Run sample app
./gradlew :sample:installDebug

# Verify obfuscation (build release APK and decompile)
./gradlew :sample:assembleRelease
jadx sample/build/outputs/apk/release/sample-release.apk
```

---

## 📋 Requirements

- Kotlin 1.9+
- KSP 2.0+
- Android Gradle Plugin 8.0+
- Min SDK 21 (Android 5.0)

---

## 📄 ProGuard Rules

Add to `proguard-rules.pro`:

```proguard
# Keep obfuscated classes
-keep class **.*Obfuscated { *; }

# Keep runtime
-keep class com.obfuscate.runtime.** { *; }
```

---

## 📄 License

MIT License - see [LICENSE](LICENSE)

---

## 🔗 Links

- **GitHub**: https://github.com/Ealireza/StringObfuscator
- **JitPack**: https://jitpack.io/#Ealireza/StringObfuscator
- **Issues**: https://github.com/Ealireza/StringObfuscator/issues

---

**Made with ❤️ for Android Security**

*Protect your strings, protect your app!*
