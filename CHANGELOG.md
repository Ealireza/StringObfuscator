# Changelog

The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

## [0.1.1] - 2026-12-28

The tag v0.1.0 did not build and was never published.

### Added
- The Gradle plugin encrypts the fixed parts of string templates and `const val` / static final fields.
- `@StringObfuscate` selects a class for the plugin, with its nested classes, lambdas and coroutines.
- Option `includeDependencies`.
- `StringDeobfuscator.reveal`: decodes a literal once and caches it.
- Publishing to GitHub Packages; the runtime ships R8 consumer rules.

### Changed
- Gradle 9.9.3, AGP 9.5.3, Kotlin 2.5.0, KSP 2.3.16; compileSdk 37.2; JDK 21 to build, JVM target 17.
- Group is `io.github.ealireza.stringobfuscator`, published to GitHub Packages instead of JitPack.
- Plugin options are Gradle properties.
- `@StringObfuscate` has binary retention.
- The plugin processes only the project's own classes; libraries need `includeDependencies = true`.

### Fixed
- **Breaking:** KSP accessor names are now camel case. `API_KEY`: `getapiKey()` is now `getApiKey()`; `userName`: `getusername()` is now `getUserName()`; `endpoints`: `getendpoints()` is now `getEndpoints()`.
- A property without a literal could take the next property's value; `"a" + b` was cut to `"a"`; a declaration in a comment could be read as the real one.
- A generated accessor returned garbage on the second call.
- The processor silently skipped URLs, dotted names, values and properties that looked like hosts, proxies or logging, and dropped such list items.
- The processor emitted templates as plain text.
- Nested classes were not encrypted; templates and `const val` stayed readable.
- `randomSeed = false` and `fixedSeed` were ignored.
- The plugin put `gradle-api` 8.2.2 on the build script classpath.
- The decoder could be instrumented itself in `WHOLE_APP` mode.
- `excludeClasses` entry `R` matched every class name ending in R.
- `StringDeobfuscator.encrypt` did not match `decrypt`.

### Removed
- `StringDeobfuscator.decrypt`, `decryptAES`, `decryptAESBase64`, `deobfuscate*` and `encrypt`, replaced by `reveal`.
- The processor's warnings about method calls.

## [0.0.4] - 2026-02-07
### Added
- Selective mode in the Gradle plugin.

## [0.0.3] - 2026-02-07
### Added
- Gradle plugin that encrypts literals in bytecode, and `StringRegistry`.

## [0.0.2] - 2025-10-30
### Changed
- The processor handles more property types.

## [0.0.1] - 2025-10-30
### Added
- `@StringObfuscate`, KSP processor, runtime and sample app.
