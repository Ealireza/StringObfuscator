package com.obfuscate.plugin

import com.android.build.api.instrumentation.AsmClassVisitorFactory
import com.android.build.api.instrumentation.ClassContext
import com.android.build.api.instrumentation.ClassData
import com.android.build.api.instrumentation.InstrumentationParameters
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.Opcodes
import org.objectweb.asm.tree.ClassNode

interface StringEncryptParams : InstrumentationParameters {
    @get:Input val mode: Property<EncryptMode>
    @get:Input val minStringLength: Property<Int>
    @get:Input val encryptionSeed: Property<Int>
    @get:Input val includeClasses: ListProperty<String>
    @get:Input val includePackages: ListProperty<String>
    @get:Input val excludeClasses: ListProperty<String>
    @get:Input val excludePackages: ListProperty<String>
    @get:Input val excludePatterns: ListProperty<String>
}

abstract class StringEncryptClassVisitorFactory : AsmClassVisitorFactory<StringEncryptParams> {

    override fun isInstrumentable(classData: ClassData): Boolean {
        val name = classData.className
        return when (selection(name, parameters.get())) {
            Selection.YES -> true
            Selection.NO -> false
            // A nested class does not carry the annotation of its outer class: createClassVisitor looks there.
            Selection.IF_ANNOTATED -> ANNOTATION in classData.classAnnotations || '$' in name
        }
    }

    override fun createClassVisitor(classContext: ClassContext, nextClassVisitor: ClassVisitor): ClassVisitor {
        val params = parameters.get()
        val data = classContext.currentClassData
        // shortcut: after only adding or removing the annotation, an incremental build can leave unchanged nested
        // classes as they were; a clean release build is always right.
        val selected = selection(data.className, params) == Selection.YES ||
            ANNOTATION in data.classAnnotations ||
            outerNames(data.className).any { outer ->
                classContext.loadClassData(outer)?.classAnnotations?.contains(ANNOTATION) == true
            }
        if (!selected) return nextClassVisitor

        val policy = StringPolicy(params.minStringLength.get(), params.excludePatterns.get())
        return encryptingVisitor(nextClassVisitor, policy, params.encryptionSeed.get())
    }

    private fun selection(name: String, params: StringEncryptParams) = select(
        name, params.mode.get(), params.includeClasses.get(), params.includePackages.get(),
        params.excludeClasses.get(), params.excludePackages.get()
    )

    private companion object {
        const val ANNOTATION = "com.obfuscate.annotation.StringObfuscate"
    }
}

internal fun encryptingVisitor(next: ClassVisitor, policy: StringPolicy, seed: Int): ClassVisitor =
    object : ClassNode(Opcodes.ASM9) {
        override fun visitEnd() {
            super.visitEnd()
            StringEncryptTransformer(this, policy, seed).transform()
            accept(next)
        }
    }

internal enum class Selection { YES, NO, IF_ANNOTATED }

internal fun select(
    name: String,
    mode: EncryptMode,
    includeClasses: List<String>,
    includePackages: List<String>,
    excludeClasses: List<String>,
    excludePackages: List<String>
): Selection {
    // The decoder must never need itself.
    if (inPackage(name, "com.obfuscate.runtime")) return Selection.NO
    val names = listOf(name) + outerNames(name)
    fun listed(classes: List<String>) = names.any { own -> classes.any { own == it || own.endsWith(".$it") } }
    return when (mode) {
        EncryptMode.SELECTED_ONLY ->
            if (listed(includeClasses) || includePackages.any { inPackage(name, it) }) Selection.YES
            else Selection.IF_ANNOTATED
        EncryptMode.WHOLE_APP ->
            if (listed(excludeClasses) || excludePackages.any { inPackage(name, it) }) Selection.NO
            else Selection.YES
    }
}

private fun inPackage(name: String, prefix: String) = name.startsWith(prefix.trimEnd('.') + ".")

/** a.B$C$1 -> a.B$C, a.B */
internal fun outerNames(name: String): List<String> =
    generateSequence(name) { it.substringBeforeLast('$', "").ifEmpty { null } }.drop(1).toList()

internal class StringPolicy(private val minLength: Int, excludePatterns: List<String>) {
    private val excluded = excludePatterns.map(::Regex)

    fun wants(text: String) = text.isNotEmpty() && text.length >= minLength && excluded.none { it.matches(text) }
}
