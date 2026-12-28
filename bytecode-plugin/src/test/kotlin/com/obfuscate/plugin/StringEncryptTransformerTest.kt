package com.obfuscate.plugin

import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassWriter
import java.io.File
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class StringEncryptTransformerTest {

    private val everything = StringPolicy(1, emptyList())

    /** Every class of Fixture.kt, encrypted the way the Android Gradle Plugin does it (frames are copied). */
    private fun encrypted(seed: Int, policy: StringPolicy = everything): Map<String, ByteArray> {
        val directory = File(Fixture::class.java.protectionDomain.codeSource.location.toURI())
        val files = directory.walk().filter { it.name.startsWith("Fixture") || it.name.startsWith("Greeter") }
        return files.associate { file ->
            val writer = ClassWriter(0)
            ClassReader(file.readBytes()).accept(encryptingVisitor(writer, policy, seed), 0)
            "com.obfuscate.plugin." + file.nameWithoutExtension to writer.toByteArray()
        }
    }

    private fun run(classes: Map<String, ByteArray>): Any? {
        val loader = object : ClassLoader(javaClass.classLoader) {
            override fun loadClass(name: String, resolve: Boolean): Class<*> =
                findLoadedClass(name)
                    ?: classes[name]?.let { defineClass(name, it, 0, it.size) }
                    ?: super.loadClass(name, resolve)
        }
        val type = loader.loadClass(Fixture::class.java.name)
        return type.getMethod("run").invoke(type.getConstructor().newInstance())
    }

    @Test
    fun `encrypted classes do the same and hold no readable text`() {
        val expected = Fixture().run()
        assertTrue("plain same object" in expected)
        val classes = encrypted(seed = 42)
        assertTrue(classes.size >= 5, "nested classes are part of the test: ${classes.keys}")
        assertEquals(expected, run(classes))
        for ((name, bytes) in classes) {
            assertFalse("plain" in bytes.toString(Charsets.ISO_8859_1), "readable text in $name")
        }
        assertEquals(expected, run(encrypted(seed = -1)))
    }

    @Test
    fun `the literal of Class forName stays for R8`() {
        val fixture = encrypted(seed = 42).getValue(Fixture::class.java.name)
        assertTrue("java.lang.String" in fixture.toString(Charsets.ISO_8859_1))
    }

    @Test
    fun `the seed decides the bytes`() {
        val name = Fixture::class.java.name
        assertContentEquals(encrypted(1).getValue(name), encrypted(1).getValue(name))
        assertFalse(encrypted(1).getValue(name).contentEquals(encrypted(2).getValue(name)))
    }

    @Test
    fun `excluded strings stay readable`() {
        val fixture = encrypted(42, StringPolicy(4, listOf("plain const"))).getValue(Fixture::class.java.name)
        assertTrue("plain const" in fixture.toString(Charsets.ISO_8859_1))
        assertFalse("plain literal" in fixture.toString(Charsets.ISO_8859_1))
    }
}
