package com.obfuscate.plugin

import com.obfuscate.cipher.StringCipher
import org.objectweb.asm.Opcodes
import org.objectweb.asm.Type
import org.objectweb.asm.tree.AbstractInsnNode
import org.objectweb.asm.tree.ClassNode
import org.objectweb.asm.tree.FieldInsnNode
import org.objectweb.asm.tree.InsnList
import org.objectweb.asm.tree.InsnNode
import org.objectweb.asm.tree.InvokeDynamicInsnNode
import org.objectweb.asm.tree.LdcInsnNode
import org.objectweb.asm.tree.MethodInsnNode
import org.objectweb.asm.tree.MethodNode
import org.objectweb.asm.tree.TypeInsnNode
import org.objectweb.asm.tree.VarInsnNode

/**
 * Replaces the readable strings of one class:
 * - a literal becomes the encrypted literal and a call of the decoder;
 * - a string template (invokedynamic makeConcatWithConstants, whose fixed parts sit in the recipe) becomes a call
 *   of a private method that appends the same parts, decoded;
 * - the value of a constant field moves from the field to the static initializer.
 *
 * shortcut: a method that is almost 64 KB large can pass the limit (3 bytes per literal); exclude such a class.
 */
internal class StringEncryptTransformer(
    private val node: ClassNode,
    private val policy: StringPolicy,
    private val seed: Int
) {
    private val isInterface = node.access and Opcodes.ACC_INTERFACE != 0
    private val concatMethods = mutableListOf<MethodNode>()

    fun transform() {
        for (method in node.methods) {
            for (insn in method.instructions.toArray()) when (insn) {
                is LdcInsnNode -> encryptLiteral(method, insn)
                is InvokeDynamicInsnNode -> encryptTemplate(method, insn)
            }
        }
        node.methods.addAll(concatMethods)
        encryptConstantFields()
    }

    private fun encrypt(text: String): String? = if (policy.wants(text)) StringCipher.encrypt(text, seed) else null

    private fun encryptLiteral(method: MethodNode, insn: LdcInsnNode) {
        val text = insn.cst as? String ?: return
        if (mustStayReadable(insn)) return
        insn.cst = encrypt(text) ?: return
        method.instructions.insert(insn, reveal())
    }

    private fun encryptTemplate(method: MethodNode, insn: InvokeDynamicInsnNode) {
        if (insn.bsm.owner != "java/lang/invoke/StringConcatFactory" || insn.name != "makeConcatWithConstants") return
        val name = "string$" + concatMethods.size
        val concat = concatMethod(name, insn.desc, insn.bsmArgs[0] as String, insn.bsmArgs.drop(1)) ?: return
        concatMethods += concat
        method.instructions.set(insn, MethodInsnNode(Opcodes.INVOKESTATIC, node.name, name, insn.desc, isInterface))
    }

    /** Null when nothing in the template is to be encrypted, or for a constant that compilers do not write. */
    private fun concatMethod(name: String, desc: String, recipe: String, constants: List<Any>): MethodNode? {
        val method = MethodNode(
            Opcodes.ACC_PRIVATE or Opcodes.ACC_STATIC or Opcodes.ACC_SYNTHETIC, name, desc, null, null
        )
        val code = method.instructions
        code.add(TypeInsnNode(Opcodes.NEW, BUILDER))
        code.add(InsnNode(Opcodes.DUP))
        code.add(MethodInsnNode(Opcodes.INVOKESPECIAL, BUILDER, "<init>", "()V", false))

        val types = Type.getArgumentTypes(desc)
        var argument = 0
        var local = 0
        var constant = 0
        var encryptedParts = 0
        val fixed = StringBuilder()
        fun flush() {
            if (fixed.isEmpty()) return
            val encrypted = encrypt(fixed.toString())
            code.add(LdcInsnNode(encrypted ?: fixed.toString()))
            if (encrypted != null) {
                code.add(reveal())
                encryptedParts++
            }
            code.add(append("Ljava/lang/String;"))
            fixed.clear()
        }
        for (char in recipe) when (char) {
            ARGUMENT -> {
                flush()
                val type = types[argument++]
                code.add(VarInsnNode(type.getOpcode(Opcodes.ILOAD), local))
                local += type.size
                code.add(append(appendType(type)))
            }
            CONSTANT -> when (val value = constants[constant++]) {
                is String, is Number -> fixed.append(value)
                else -> return null
            }
            else -> fixed.append(char)
        }
        flush()
        if (encryptedParts == 0) return null
        code.add(MethodInsnNode(Opcodes.INVOKEVIRTUAL, BUILDER, "toString", "()Ljava/lang/String;", false))
        code.add(InsnNode(Opcodes.ARETURN))
        method.maxStack = 3 // the builder and a long or double
        method.maxLocals = local
        return method
    }

    private fun appendType(type: Type): String = when (type.sort) {
        Type.BYTE, Type.SHORT -> "I"
        Type.BOOLEAN, Type.CHAR, Type.INT, Type.LONG, Type.FLOAT, Type.DOUBLE -> type.descriptor
        else -> if (type.descriptor == "Ljava/lang/String;") type.descriptor else "Ljava/lang/Object;"
    }

    private fun append(type: String) =
        MethodInsnNode(Opcodes.INVOKEVIRTUAL, BUILDER, "append", "($type)Ljava/lang/StringBuilder;", false)

    private fun encryptConstantFields() {
        val code = InsnList()
        for (field in node.fields) {
            val encrypted = encrypt(field.value as? String ?: continue) ?: continue
            field.value = null
            // Compilers also note the value on final instance fields, whose constructor assigns it anyway.
            if (field.access and Opcodes.ACC_STATIC == 0) continue
            code.add(LdcInsnNode(encrypted))
            code.add(reveal())
            code.add(FieldInsnNode(Opcodes.PUTSTATIC, node.name, field.name, field.desc))
        }
        if (code.size() == 0) return
        val initializer = node.methods.find { it.name == "<clinit>" }
            ?: MethodNode(Opcodes.ACC_STATIC, "<clinit>", "()V", null, null).also {
                it.instructions.add(InsnNode(Opcodes.RETURN))
                node.methods.add(it)
            }
        initializer.instructions.insert(code)
        initializer.maxStack = maxOf(initializer.maxStack, 1)
    }

    /** R8 and the Compose compiler look at the literal argument of some calls; encrypted, they could not. */
    private fun mustStayReadable(literal: LdcInsnNode): Boolean {
        var next: AbstractInsnNode? = literal.next
        while (next != null) {
            if (next is MethodInsnNode) {
                return next.owner to next.name in READS_LITERAL ||
                    next.owner == "kotlin/jvm/internal/Intrinsics" &&
                    (next.name.startsWith("check") || next.name.startsWith("throw"))
            }
            // Labels and lines, and what builds the Class[] of getMethod(name, Class...).
            if (next.opcode !in BETWEEN && !(next is LdcInsnNode && next.cst is Type)) return false
            next = next.next
        }
        return false
    }

    private fun reveal() = MethodInsnNode(
        Opcodes.INVOKESTATIC, "com/obfuscate/runtime/StringDeobfuscator", "reveal",
        "(Ljava/lang/String;)Ljava/lang/String;", false
    )

    private companion object {
        const val BUILDER = "java/lang/StringBuilder"

        /** The two marks of a concat recipe. */
        val ARGUMENT = Char(1)
        val CONSTANT = Char(2)

        val BETWEEN = setOf(
            -1, Opcodes.ICONST_0, Opcodes.ICONST_1, Opcodes.ICONST_2, Opcodes.ICONST_3, Opcodes.ICONST_4,
            Opcodes.ICONST_5, Opcodes.BIPUSH, Opcodes.ANEWARRAY, Opcodes.DUP, Opcodes.AASTORE, Opcodes.GETSTATIC
        )

        val READS_LITERAL: Set<Pair<String, String>> = buildSet {
            for (name in listOf("forName", "getField", "getDeclaredField", "getMethod", "getDeclaredMethod")) {
                add("java/lang/Class" to name)
            }
            for (type in listOf("Integer", "Long", "Reference")) {
                add("java/util/concurrent/atomic/Atomic${type}FieldUpdater" to "newUpdater")
            }
            for (name in listOf("sourceInformation", "sourceInformationMarkerStart", "traceEventStart")) {
                add("androidx/compose/runtime/ComposerKt" to name)
            }
        }
    }
}
