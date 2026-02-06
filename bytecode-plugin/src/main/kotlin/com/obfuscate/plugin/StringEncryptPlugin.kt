package com.obfuscate.plugin

import com.android.build.api.instrumentation.AsmClassVisitorFactory
import com.android.build.api.instrumentation.ClassContext
import com.android.build.api.instrumentation.ClassData
import com.android.build.api.instrumentation.FramesComputationMode
import com.android.build.api.instrumentation.InstrumentationParameters
import com.android.build.api.instrumentation.InstrumentationScope
import com.android.build.api.variant.AndroidComponentsExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.Optional
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes
import java.security.SecureRandom
import java.util.Base64

/**
 * Gradle plugin that automatically encrypts string literals in bytecode.
 * 
 * Usage in build.gradle.kts:
 * ```kotlin
 * plugins {
 *     id("com.obfuscate.string-encrypt")
 * }
 * 
 * stringEncrypt {
 *     enabled = true
 *     mode = EncryptMode.SELECTED_ONLY  // or WHOLE_APP
 *     includeClasses = listOf(
 *         "com.myapp.secrets.ApiConfig",
 *         "com.myapp.ui.Splash"
 *     )
 *     randomSeed = true  // Generate new key each build
 * }
 * ```
 */
class StringEncryptPlugin : Plugin<Project> {
    
    override fun apply(project: Project) {
        // Create extension for configuration
        val extension = project.extensions.create(
            "stringEncrypt",
            StringEncryptExtension::class.java
        )
        
        // Generate random seed at configuration time
        val buildSeed = if (extension.randomSeed) {
            SecureRandom().nextInt()
        } else {
            extension.fixedSeed
        }
        
        // Apply to Android project
        project.pluginManager.withPlugin("com.android.application") {
            configureTransform(project, extension, buildSeed)
        }
        
        project.pluginManager.withPlugin("com.android.library") {
            configureTransform(project, extension, buildSeed)
        }
    }
    
    private fun configureTransform(project: Project, extension: StringEncryptExtension, buildSeed: Int) {
        val androidComponents = project.extensions.getByType(AndroidComponentsExtension::class.java)
        
        // Generate a new random seed for this build
        val actualSeed = if (extension.randomSeed) {
            SecureRandom().nextInt()
        } else {
            buildSeed
        }
        
        project.logger.lifecycle("StringEncrypt: Using seed ${actualSeed.toString(16)} for this build")
        
        androidComponents.onVariants { variant ->
            // Only apply to release builds by default
            val isRelease = variant.name.contains("release", ignoreCase = true)
            val shouldApply = extension.enabled && (isRelease || extension.applyToDebug)
            
            if (!shouldApply) {
                project.logger.info("StringEncrypt: Skipping ${variant.name} (enabled=${extension.enabled}, isRelease=$isRelease)")
                return@onVariants
            }
            
            project.logger.lifecycle("StringEncrypt: Applying to ${variant.name} with mode=${extension.mode}")
            
            variant.instrumentation.transformClassesWith(
                StringEncryptClassVisitorFactory::class.java,
                InstrumentationScope.ALL
            ) { params ->
                params.minStringLength.set(extension.minStringLength)
                params.excludePackages.set(extension.excludePackages)
                params.excludeClasses.set(extension.excludeClasses)
                params.excludePatterns.set(extension.excludePatterns)
                params.mode.set(extension.mode.name)
                params.includeClasses.set(extension.includeClasses)
                params.includePackages.set(extension.includePackages)
                params.encryptionSeed.set(actualSeed)
            }
            
            variant.instrumentation.setAsmFramesComputationMode(
                FramesComputationMode.COMPUTE_FRAMES_FOR_INSTRUMENTED_METHODS
            )
        }
    }
}

/**
 * Encryption mode for the plugin.
 */
enum class EncryptMode {
    /** Encrypt strings in ALL classes (except excluded) */
    WHOLE_APP,
    
    /** Encrypt strings ONLY in specified classes/packages */
    SELECTED_ONLY
}

/**
 * Extension for configuring string encryption.
 */
open class StringEncryptExtension {
    /** Enable/disable the plugin */
    var enabled: Boolean = true
    
    /** Apply to debug builds as well (default: release only) */
    var applyToDebug: Boolean = false
    
    /** Encryption mode: WHOLE_APP or SELECTED_ONLY */
    var mode: EncryptMode = EncryptMode.WHOLE_APP
    
    /** Minimum string length to encrypt (shorter strings are skipped) */
    var minStringLength: Int = 4
    
    /** 
     * Use random seed for each build (recommended for security).
     * When true, generates a new encryption key each build.
     */
    var randomSeed: Boolean = true
    
    /** Fixed seed to use when randomSeed is false (for reproducible builds) */
    var fixedSeed: Int = 0x5F3759DF
    
    // ============== INCLUDE Lists (for SELECTED_ONLY mode) ==============
    
    /** 
     * Specific class names to INCLUDE for encryption (SELECTED_ONLY mode).
     * Use fully qualified names like "com.myapp.secrets.ApiConfig"
     */
    var includeClasses: List<String> = emptyList()
    
    /** 
     * Package prefixes to INCLUDE for encryption (SELECTED_ONLY mode).
     * Use full package names like "com.myapp.secrets"
     */
    var includePackages: List<String> = emptyList()
    
    // ============== EXCLUDE Lists (for WHOLE_APP mode) ==============
    
    /** Package prefixes to exclude from transformation */
    var excludePackages: List<String> = listOf(
        "android.",
        "androidx.",
        "kotlin.",
        "kotlinx.",
        "java.",
        "javax.",
        "com.google.",
        "org.jetbrains."
    )
    
    /** Specific class names to exclude */
    var excludeClasses: List<String> = listOf(
        "BuildConfig",
        "R",
        "R$"
    )
    
    /** Regex patterns for strings to exclude */
    var excludePatterns: List<String> = listOf(
        "^\\d+$",           // Pure numbers
        "^\\s*$",           // Whitespace only
        "^[a-z_]+$",        // Simple identifiers
        "^%[sd]$"           // Format specifiers
    )
}

/**
 * Parameters passed to the class visitor factory.
 */
interface StringEncryptParams : InstrumentationParameters {
    @get:Input
    val minStringLength: Property<Int>
    
    @get:Input
    val mode: Property<String>
    
    @get:Input
    val encryptionSeed: Property<Int>
    
    @get:Input
    @get:Optional
    val excludePackages: ListProperty<String>
    
    @get:Input
    @get:Optional
    val excludeClasses: ListProperty<String>
    
    @get:Input
    @get:Optional  
    val excludePatterns: ListProperty<String>
    
    @get:Input
    @get:Optional
    val includeClasses: ListProperty<String>
    
    @get:Input
    @get:Optional
    val includePackages: ListProperty<String>
}

/**
 * Factory that creates ASM class visitors for bytecode transformation.
 */
abstract class StringEncryptClassVisitorFactory : 
    AsmClassVisitorFactory<StringEncryptParams> {
    
    override fun createClassVisitor(
        classContext: ClassContext,
        nextClassVisitor: ClassVisitor
    ): ClassVisitor {
        return StringEncryptClassVisitor(
            api = Opcodes.ASM9,
            classVisitor = nextClassVisitor,
            className = classContext.currentClassData.className,
            minStringLength = parameters.get().minStringLength.get(),
            excludePatterns = parameters.get().excludePatterns.getOrElse(emptyList()),
            encryptionSeed = parameters.get().encryptionSeed.get()
        )
    }
    
    override fun isInstrumentable(classData: ClassData): Boolean {
        val className = classData.className
        val params = parameters.get()
        val mode = EncryptMode.valueOf(params.mode.get())
        
        return when (mode) {
            EncryptMode.SELECTED_ONLY -> {
                // Only encrypt if class is in include list
                val includeClasses = params.includeClasses.getOrElse(emptyList())
                val includePackages = params.includePackages.getOrElse(emptyList())
                
                // Check if class matches any include pattern
                val matchesClass = includeClasses.any { include ->
                    className == include || className.endsWith(".$include")
                }
                val matchesPackage = includePackages.any { prefix ->
                    className.startsWith(prefix)
                }
                
                matchesClass || matchesPackage
            }
            
            EncryptMode.WHOLE_APP -> {
                // Encrypt all except excluded
                val excludePackages = params.excludePackages.getOrElse(emptyList())
                val excludeClasses = params.excludeClasses.getOrElse(emptyList())
                
                // Check excluded packages
                if (excludePackages.any { className.startsWith(it) }) {
                    return false
                }
                
                // Check excluded classes
                if (excludeClasses.any { className.endsWith(it) || className.contains("$it$") }) {
                    return false
                }
                
                true
            }
        }
    }
}

/**
 * ASM ClassVisitor that transforms string literals.
 */
class StringEncryptClassVisitor(
    api: Int,
    classVisitor: ClassVisitor,
    private val className: String,
    private val minStringLength: Int,
    private val excludePatterns: List<String>,
    private val encryptionSeed: Int
) : ClassVisitor(api, classVisitor) {
    
    private val compiledPatterns = excludePatterns.map { Regex(it) }
    
    override fun visitMethod(
        access: Int,
        name: String?,
        descriptor: String?,
        signature: String?,
        exceptions: Array<out String>?
    ): MethodVisitor? {
        val mv = super.visitMethod(access, name, descriptor, signature, exceptions)
        return if (mv != null) {
            StringEncryptMethodVisitor(
                api, mv, className, name ?: "", 
                minStringLength, compiledPatterns, encryptionSeed
            )
        } else {
            null
        }
    }
}

/**
 * ASM MethodVisitor that replaces LDC string instructions with encrypted versions.
 */
class StringEncryptMethodVisitor(
    api: Int,
    methodVisitor: MethodVisitor,
    private val className: String,
    private val methodName: String,
    private val minStringLength: Int,
    private val excludePatterns: List<Regex>,
    private val encryptionSeed: Int
) : MethodVisitor(api, methodVisitor) {
    
    override fun visitLdcInsn(value: Any?) {
        if (value is String && shouldEncrypt(value)) {
            // Encrypt the string
            val encrypted = encryptString(value)
            
            // Replace: LDC "original"
            // With:    LDC "encrypted_base64"
            //          INVOKESTATIC StringDeobfuscator.decrypt(String)String
            super.visitLdcInsn(encrypted)
            super.visitMethodInsn(
                Opcodes.INVOKESTATIC,
                "com/obfuscate/runtime/StringDeobfuscator",
                "decrypt",
                "(Ljava/lang/String;)Ljava/lang/String;",
                false
            )
        } else {
            super.visitLdcInsn(value)
        }
    }
    
    private fun shouldEncrypt(value: String): Boolean {
        // Skip short strings
        if (value.length < minStringLength) return false
        
        // Skip strings matching exclude patterns
        if (excludePatterns.any { it.matches(value) }) return false
        
        // Skip common non-sensitive patterns
        if (value.startsWith("android.") || 
            value.startsWith("java.") ||
            value.startsWith("kotlin.") ||
            value.startsWith("androidx.")) {
            return false
        }
        
        return true
    }
    
    private fun encryptString(value: String): String {
        // XOR encryption with build-specific random key
        val random = java.util.Random((encryptionSeed.toLong() shl 32) or value.hashCode().toLong())
        val key = (random.nextInt() and 0xFF).toByte()
        val bytes = value.toByteArray(Charsets.UTF_8)
        
        // XOR each byte with key + position-based salt
        for (i in bytes.indices) {
            val salt = ((i * 7 + encryptionSeed) and 0xFF).toByte()
            bytes[i] = (bytes[i].toInt() xor key.toInt() xor salt.toInt()).toByte()
        }
        
        // Append seed (4 bytes) + key (1 byte)
        val seedBytes = byteArrayOf(
            ((encryptionSeed shr 24) and 0xFF).toByte(),
            ((encryptionSeed shr 16) and 0xFF).toByte(),
            ((encryptionSeed shr 8) and 0xFF).toByte(),
            (encryptionSeed and 0xFF).toByte()
        )
        val result = bytes + seedBytes + key
        
        // Base64 encode
        return Base64.getEncoder().encodeToString(result)
    }
}
