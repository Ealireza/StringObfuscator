# Contributing

Open an issue with the versions (Gradle, AGP, Kotlin, KSP), steps to reproduce and a code sample, or a pull request against `main`.

## Build and test

JDK 21 and an Android SDK. The Gradle plugin is an included build, so name it:

```bash
./gradlew build :bytecode-plugin:build
./gradlew :sample:assembleRelease   # then check the APK, see GETTING_STARTED.md
```

Modules are listed in [PROJECT_STRUCTURE.txt](PROJECT_STRUCTURE.txt). The encrypted format is shared by `cipher/` and `runtime/src/decoder/`: change both together.

Follow the [Kotlin coding conventions](https://kotlinlang.org/docs/coding-conventions.html), add a test with a fix and a line in [CHANGELOG.md](CHANGELOG.md).
