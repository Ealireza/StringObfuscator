# Choosing what to encrypt

Setup and all options are in the [README](README.md). The plugin recipes:

## Everything in the project (default)

```kotlin
stringEncrypt {
    excludePackages = listOf("android", "androidx", "kotlin", "kotlinx", "java", "javax", "com.google", "org.jetbrains", "com.myapp.generated")
}
```

## Only some classes

```kotlin
stringEncrypt {
    mode = EncryptMode.SELECTED_ONLY          // plus every @StringObfuscate class
    includeClasses = listOf("com.myapp.ApiConfig", "LoginClient")
    includePackages = listOf("com.myapp.secrets")
}
```

## Every string, however short

```kotlin
stringEncrypt {
    minStringLength = 1
    excludePatterns = emptyList()
}
```
