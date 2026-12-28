# Getting started

Install and configure as described in the [README](README.md). Then check that it worked.

## Check the release APK

1. Build it: `./gradlew :app:assembleRelease` (in this repository: `:sample:assembleRelease`).
2. Unzip the APK and search the dex files for a string you expect to be hidden:

```bash
unzip -o app-release.apk 'classes*.dex' -d dex
grep -a "api.example.com" dex/*.dex   # should print nothing
```

3. Run the app. It has to behave as before.

## If a string is still there

- Is the variant a release variant, or `applyToDebug = true`?
- In `SELECTED_ONLY` mode, is every class that holds the string selected? A `const val` is copied into the classes that use it.
- Is it shorter than `minStringLength`, matched by `excludePatterns`, or in an [intentionally readable place](README.md#what-it-does-and-does-not-protect)?
- Is it in a library? See `includeDependencies`.
- Do a clean build.

## If the generated `*Obfuscated` class is missing

Check that the KSP plugin and `ksp(...)` dependency are present, and read the build warnings: a property that is not initialised with literals is skipped. Generated files are under `build/generated/ksp/<variant>/kotlin/`.
