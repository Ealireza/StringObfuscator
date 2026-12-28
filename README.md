# StringObfuscator

Encrypts the string literals of an Android / Kotlin app at build time, so that a decompiler or `strings` does not show them in the APK.

## What it does and does not protect

It is **obfuscation, not cryptography**. Everything needed to decode the strings ships inside the app, so anyone who runs it, hooks it or reads the decoder can get them back. It raises the effort of static analysis and no more. Real secrets (server keys, signing keys, passwords) belong on a server, not in an app.

Left readable on purpose:

- names that R8 has to see (`Class.forName`, `getDeclaredField`, `getMethod`, `Atomic*FieldUpdater`)
- Kotlin `Intrinsics` null-check names and Compose compiler trace information
- annotation arguments, resources and the manifest
- strings shorter than `minStringLength` or matched by `excludePatterns`

There are two ways to use it, independent of each other:

| | Gradle plugin | KSP processor |
|---|---|---|
| Changes | the bytecode; your source stays as it is | generates `<Name>Obfuscated` objects that you call |
| Covers | literals, the fixed parts of string templates, `const val` / static final fields | string properties of annotated classes |
| Original literal | replaced | **still in your class**, unless the plugin covers it |

Use the plugin unless you have a reason not to.

## Install

The artifacts are on GitHub Packages. GitHub asks for a token with the `read:packages` scope even for public packages. Put it in `~/.gradle/gradle.properties`, never in the project:

```properties
gpr.user=your-github-user
gpr.key=your-token
```

`settings.gradle.kts`:

```kotlin
pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
        maven("https://maven.pkg.github.com/Ealireza/StringObfuscator") {
            credentials {
                username = providers.gradleProperty("gpr.user").orNull ?: System.getenv("GITHUB_ACTOR")
                password = providers.gradleProperty("gpr.key").orNull ?: System.getenv("GITHUB_TOKEN")
            }
            content {
                includeGroup("com.obfuscate.string-encrypt") // plugin marker
                includeGroup("io.github.ealireza.stringobfuscator")
            }
        }
    }
}

dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        maven("https://maven.pkg.github.com/Ealireza/StringObfuscator") {
            credentials {
                username = providers.gradleProperty("gpr.user").orNull ?: System.getenv("GITHUB_ACTOR")
                password = providers.gradleProperty("gpr.key").orNull ?: System.getenv("GITHUB_TOKEN")
            }
            content { includeGroup("io.github.ealireza.stringobfuscator") }
        }
    }
}
```

Root `build.gradle.kts` (declare it next to the Android plugin):

```kotlin
plugins {
    id("com.android.application") version "9.5.3" apply false
    id("com.obfuscate.string-encrypt") version "0.1.1" apply false
    id("com.google.devtools.ksp") version "2.3.16" apply false // KSP processor only
}
```

Built with Gradle 9.9.3, AGP 9.5.3, Kotlin 2.5.0, KSP 2.3.16, JDK 21 and JVM target 17; compileSdk 37.2, minSdk 21. Older versions have not been tried.

## Gradle plugin

`app/build.gradle.kts` (application or library module):

```kotlin
import com.obfuscate.plugin.EncryptMode

plugins {
    id("com.android.application")
    id("com.obfuscate.string-encrypt")
}

dependencies {
    implementation("io.github.ealireza.stringobfuscator:stringobfuscator-runtime:0.1.1")
    implementation("io.github.ealireza.stringobfuscator:stringobfuscator-annotation:0.1.1")
}

stringEncrypt {
    mode = EncryptMode.SELECTED_ONLY
    includePackages = listOf("com.myapp.login")
}
```

In `SELECTED_ONLY` mode a class is selected by `@StringObfuscate`, `includeClasses` or `includePackages`. A selected class includes its nested classes, lambdas and coroutines.

```kotlin
@StringObfuscate
class LoginClient {
    fun url(user: String) = "https://api.example.com/users/$user"
}
```

A `const val` is copied by the compiler into every class that uses it. In `SELECTED_ONLY` mode, select those classes too, or the text stays readable there.

Only release variants are processed unless `applyToDebug` is true. To check the result, see [GETTING_STARTED.md](GETTING_STARTED.md).

### Options

Set them with `=` in `stringEncrypt { }`. Assigning a list replaces the default list.

| Option | Default | Meaning |
|---|---|---|
| `enabled` | `true` | switch the plugin off |
| `applyToDebug` | `false` | also process debug variants |
| `mode` | `EncryptMode.WHOLE_APP` | `WHOLE_APP`: every class of the project except the excluded ones. `SELECTED_ONLY`: only selected classes |
| `minStringLength` | `4` | shorter strings stay readable |
| `randomSeed` | `true` | a new seed for every build |
| `fixedSeed` | `0x5F3759DF` | the seed when `randomSeed = false` (reproducible output) |
| `includeClasses` | empty | `SELECTED_ONLY`: full class names, or the last part of the name |
| `includePackages` | empty | `SELECTED_ONLY`: packages and their subpackages |
| `excludeClasses` | `BuildConfig`, `R` | `WHOLE_APP`: full or simple class names |
| `excludePackages` | `android`, `androidx`, `kotlin`, `kotlinx`, `java`, `javax`, `com.google`, `org.jetbrains` | `WHOLE_APP`: packages and their subpackages |
| `excludePatterns` | numbers, white space, `[a-z_]+`, `%s` / `%d`, platform class names | regexes; a string matching one as a whole stays readable. `emptyList()` encrypts everything |
| `includeDependencies` | `false` | also process library jars; slow with `randomSeed` |

Limits: intermediate class files, and so the AAR of a library module, keep the old texts as unused constant pool entries; D8 / R8 drop them, so check the APK. A method close to the 64 KB size limit can pass it (exclude that class). After only adding or removing `@StringObfuscate`, an incremental build can leave unchanged nested classes as they were; make release builds clean.

## KSP processor

```kotlin
plugins {
    id("com.android.application")
    id("com.google.devtools.ksp")
}

dependencies {
    implementation("io.github.ealireza.stringobfuscator:stringobfuscator-annotation:0.1.1")
    implementation("io.github.ealireza.stringobfuscator:stringobfuscator-runtime:0.1.1")
    ksp("io.github.ealireza.stringobfuscator:stringobfuscator-processor:0.1.1")
}
```

```kotlin
@StringObfuscate
object ApiConfig {
    const val API_KEY = "example"
    val endpoints = listOf("/users", "/posts")
}

ApiConfigObfuscated.getApiKey()
ApiConfigObfuscated.getEndpoints()
```

Supported: `String`, and `Array`, `List`, `MutableList`, `Set`, `MutableSet` of `String`, initialised with literals (`trimIndent()` / `trimMargin()` included). Anything else, such as templates or concatenation, is skipped with a warning. More in [docs/USAGE_EXAMPLE.md](docs/USAGE_EXAMPLE.md).

## StringRegistry

Part of the runtime: keeps strings AES-encrypted in memory under a key derived from the app's signing certificate and package name.

```kotlin
StringRegistry.init(context)                 // once, in Application.onCreate
StringRegistry.register("token", value)
val token = S["token"]                       // S is an alias of StringRegistry
```

Also `registerAll`, `getOrDefault`, `contains`, `keys`, `clear` and `initWithSeed`. It does not hide literals: a literal passed to `register()` is in the APK unless the plugin covers that class. It is meant for values that arrive at run time.

## R8

No keep rules are needed. The runtime's consumer rules tell R8 that `reveal` has no side effects, so strings that are only used by code R8 removes (stripped log calls, for example) disappear with it.

## Migrating from 0.0.4

1. Remove the JitPack repository and add GitHub Packages as above. The group is now `io.github.ealireza.stringobfuscator`; the plugin id is unchanged.
2. The plugin no longer processes libraries by default. Set `includeDependencies = true` if you relied on that.
3. KSP accessor names are camel case now: `getapiKey()` is `getApiKey()`, `getendpoints()` is `getEndpoints()`. Rename the calls.
4. `StringDeobfuscator.decrypt`, `decryptAES`, `decryptAESBase64`, `deobfuscate*` and `encrypt` are gone; the generated code calls `StringDeobfuscator.reveal`. Rebuild to regenerate it.
5. Delete the old keep rules for `*Obfuscated` classes and the runtime.

Details in [CHANGELOG.md](CHANGELOG.md).

## More

[Contributing](CONTRIBUTING.md) · [Publishing](PUBLISHING.md) · [Security](SECURITY.md) · [MIT license](LICENSE)
