package com.obfuscate.annotation

/**
 * Marks a class whose string literals must not appear in the APK.
 *
 * With the `com.obfuscate.string-encrypt` Gradle plugin every literal of the class and of its nested classes,
 * lambdas and coroutines is encrypted in the bytecode; the source stays as it is.
 *
 * With the KSP processor a `<Name>Obfuscated` object with one accessor per string property is generated.
 */
@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.BINARY) // the Gradle plugin reads it from the class file
annotation class StringObfuscate
