# KSP processor examples

Setup is in the [README](../README.md#ksp-processor). Remember that the processor only adds accessors: the original literals stay in your classes unless the [Gradle plugin](../README.md#gradle-plugin) covers them.

## Names

The generated object is a top-level object in the package of the annotated class, named after the class's simple name.

```kotlin
package com.myapp

sealed class Environment {
    @StringObfuscate
    object Production {
        const val API_URL = "https://api.example.com"
    }
}

ProductionObfuscated.getApiUrl() // not Environment.ProductionObfuscated
```

A companion object is called `Companion`:

```kotlin
class PaymentService {
    @StringObfuscate
    companion object {
        const val GATEWAY_URL = "https://payment.example.com"
    }
}

CompanionObfuscated.getGatewayUrl()
```

Two annotated classes with the same simple name in one package (two companions, for example) would generate the same file and fail the build.

## Constructor defaults and collections

```kotlin
@StringObfuscate
class DatabaseConfig(
    val host: String = "db.example.com",
    val replicas: List<String> = listOf("a.example.com", "b.example.com"),
)

DatabaseConfigObfuscated.getHost()     // the default written in the source, not an instance's value
DatabaseConfigObfuscated.getReplicas()
```

## Skipped, with a warning

```kotlin
val url = "https://$host"             // template
val path = "/v1" + "/users"           // concatenation
val names = listOf("a", other)        // one element is not a literal: the whole property is skipped
```
