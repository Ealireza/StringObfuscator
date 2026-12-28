package com.obfuscate.plugin

import com.android.build.api.instrumentation.FramesComputationMode
import com.android.build.api.instrumentation.InstrumentationScope
import com.android.build.api.variant.AndroidComponentsExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.provider.ValueSource
import org.gradle.api.provider.ValueSourceParameters
import java.security.SecureRandom

/**
 * Encrypts string literals in the bytecode of an Android app or library.
 *
 * ```kotlin
 * plugins { id("com.obfuscate.string-encrypt") }
 *
 * stringEncrypt {
 *     mode = EncryptMode.SELECTED_ONLY // classes with @StringObfuscate, and:
 *     includeClasses = listOf("com.myapp.secrets.ApiConfig")
 *     includePackages = listOf("com.myapp.login")
 * }
 * ```
 */
class StringEncryptPlugin : Plugin<Project> {

    override fun apply(project: Project) {
        val extension = project.extensions.create("stringEncrypt", StringEncryptExtension::class.java)
        for (android in listOf("com.android.application", "com.android.library")) {
            project.pluginManager.withPlugin(android) { configure(project, extension) }
        }
    }

    private fun configure(project: Project, extension: StringEncryptExtension) {
        val components = project.extensions.getByType(AndroidComponentsExtension::class.java)
        // Runs after the build script, so the extension holds the user's values here (and not before).
        components.onVariants { variant ->
            val isRelease = variant.name.contains("release", ignoreCase = true)
            if (!extension.enabled.get() || !(isRelease || extension.applyToDebug.get())) return@onVariants

            val scope = if (extension.includeDependencies.get()) InstrumentationScope.ALL else InstrumentationScope.PROJECT
            variant.instrumentation.transformClassesWith(StringEncryptClassVisitorFactory::class.java, scope) { params ->
                params.mode.set(extension.mode)
                params.minStringLength.set(extension.minStringLength)
                params.includeClasses.set(extension.includeClasses)
                params.includePackages.set(extension.includePackages)
                params.excludeClasses.set(extension.excludeClasses)
                params.excludePackages.set(extension.excludePackages)
                params.excludePatterns.set(extension.excludePatterns)
                params.encryptionSeed.set(
                    if (extension.randomSeed.get()) project.providers.of(RandomSeed::class.java) {} else extension.fixedSeed
                )
            }
            // No new branches are written, so the frames of the compiler stay right.
            variant.instrumentation.setAsmFramesComputationMode(FramesComputationMode.COPY_FRAMES)
        }
    }
}

/** Asked again in every build, also when the configuration cache is used. */
internal abstract class RandomSeed : ValueSource<Int, ValueSourceParameters.None> {
    override fun obtain(): Int = SecureRandom().nextInt()
}

enum class EncryptMode {
    /** Every class of the project, except the excluded ones. */
    WHOLE_APP,

    /** Only classes with `@StringObfuscate` and the included classes and packages. */
    SELECTED_ONLY
}

/** The `stringEncrypt { }` block. A class name always stands for its nested classes, lambdas and coroutines too. */
abstract class StringEncryptExtension {
    abstract val enabled: Property<Boolean>

    /** Release variants only, unless this is true. */
    abstract val applyToDebug: Property<Boolean>
    abstract val mode: Property<EncryptMode>

    /** Shorter strings stay readable. */
    abstract val minStringLength: Property<Int>

    /** A new seed for every build. False: the same source gives the same bytes ([fixedSeed]). */
    abstract val randomSeed: Property<Boolean>
    abstract val fixedSeed: Property<Int>

    /** SELECTED_ONLY: full names, or the last part of the name. */
    abstract val includeClasses: ListProperty<String>

    /** SELECTED_ONLY: packages with their subpackages. */
    abstract val includePackages: ListProperty<String>

    /** WHOLE_APP: full or simple names. */
    abstract val excludeClasses: ListProperty<String>

    /** WHOLE_APP: packages with their subpackages. */
    abstract val excludePackages: ListProperty<String>

    /** Strings that match one of these regular expressions as a whole stay readable. Empty: encrypt every string. */
    abstract val excludePatterns: ListProperty<String>

    /** Also the classes of libraries. Slow with [randomSeed]: every library is processed again in every build. */
    abstract val includeDependencies: Property<Boolean>

    init {
        enabled.convention(true)
        applyToDebug.convention(false)
        mode.convention(EncryptMode.WHOLE_APP)
        minStringLength.convention(4)
        randomSeed.convention(true)
        fixedSeed.convention(0x5F3759DF)
        includeDependencies.convention(false)
        excludeClasses.convention(listOf("BuildConfig", "R"))
        excludePackages.convention(
            listOf("android", "androidx", "kotlin", "kotlinx", "java", "javax", "com.google", "org.jetbrains")
        )
        excludePatterns.convention(
            listOf(
                """\d+""", // numbers
                """\s*""", // white space
                "[a-z_]+", // simple identifiers
                "%[sd]", // format specifiers
                """(android|androidx|java|kotlin)\..*""" // platform names
            )
        )
    }
}
