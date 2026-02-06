# Quick Reference

## Layer 1: KSP Annotation

```kotlin
@StringObfuscate
object Secrets {
    const val KEY = "value"
}

// Usage:
SecretsObfuscated.getKey()
```

## Layer 2: StringRegistry

```kotlin
// Initialize
StringRegistry.init(context)

// Register
S.register("key", "value")
S.registerAll("k1" to "v1", "k2" to "v2")

// Use
val value = S["key"]
val value = S.getOrDefault("key", "default")
```

## Layer 3: Bytecode Plugin

```kotlin
// build.gradle.kts
plugins {
    id("com.obfuscate.string-encrypt")
}

stringEncrypt {
    enabled = true
    applyToDebug = false
    minStringLength = 4
    excludePackages = listOf("android.", "kotlin.")
    excludeClasses = listOf("BuildConfig", "R")
}
```

## Gradle Dependencies

```kotlin
dependencies {
    implementation("com.github.Ealireza.StringObfuscator:stringobfuscator-annotation:v0.0.3")
    implementation("com.github.Ealireza.StringObfuscator:stringobfuscator-runtime:v0.0.3")
    ksp("com.github.Ealireza.StringObfuscator:stringobfuscator-processor:v0.0.3")
}
```

## ProGuard Rules

```proguard
-keep class **.*Obfuscated { *; }
-keep class com.obfuscate.runtime.** { *; }
```

## Verification

```bash
./gradlew assembleRelease
jadx app-release.apk
# Search for secrets - should NOT appear!
```
