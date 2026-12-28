package com.obfuscate.processor

import com.obfuscate.cipher.StringCipher
import com.obfuscate.runtime.StringDeobfuscator
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SourceParserTest {

    private fun values(source: String, name: String = "x", line: Int = 1): List<String> {
        val parsed = parseInitializer(source, line, name)
        check(parsed is Initializer.Literals) { "$source -> $parsed" }
        return parsed.values
    }

    private fun assertSkipped(source: String, name: String = "x") {
        val parsed = parseInitializer(source, 1, name)
        assertTrue(parsed is Initializer.Unsupported, "$source -> $parsed")
    }

    @Test
    fun urlsDottedNamesAndListItemsAreKept() {
        assertEquals(listOf("https://api.example.com"), values("""const val x = "https://api.example.com" // note"""))
        assertEquals(
            listOf("localhost", "http.proxyHost", "log message"),
            values("""val x = listOf("localhost", "http.proxyHost", "log message")""")
        )
    }

    @Test
    fun accessorNames() {
        assertEquals("getApiKey", accessorName("API_KEY"))
        assertEquals("getUserName", accessorName("userName"))
        assertEquals("getEndpoints", accessorName("endpoints"))
        assertEquals("getUrl2", accessorName("url2"))
    }

    @Test
    fun templatesAreSkipped() {
        assertSkipped("""val x = "a${'$'}name" """)
        assertSkipped("""val x = "a${'$'}{b("c")}d" """)
        assertSkipped("val x = \"\"\"a\\\$name\"\"\"")
        assertSkipped("""val x = listOf("a", "${'$'}b")""")
    }

    @Test
    fun loneAndEscapedDollarsArePlainText() {
        assertEquals(listOf("cost: 5$"), values("""val x = "cost: 5$" """))
        assertEquals(listOf("\$name $ 1"), values("""val x = "\${'$'}name $ 1" """))
    }

    @Test
    fun declarationsInCommentsAndStringsAreIgnored() {
        val source = """
            /** val x = "from KDoc" /* nested */ */
            // val x = "from a comment"
            val y = "val x = no"; val x = "real"
        """.trimIndent()
        assertEquals(listOf("real"), values(source))
    }

    @Test
    fun partialAndForeignInitialisersAreSkipped() {
        assertSkipped("""class A(val x: String, val y: String = "other")""")
        assertSkipped("""val x = "https://" + host""")
        assertSkipped("""val x = "abc".reversed()""")
        assertSkipped("val x = listOf(\"a\")\n    + more")
        assertSkipped("""val x = listOf("a", other)""")
        assertSkipped("""val x: String get() = "a" """)
    }

    @Test
    fun escapes() {
        assertEquals(listOf("a\n\t\"\\'A"), values("""val x: String = "a\n\t\"\\\'\u0041" """))
    }

    @Test
    fun rawStringsWithTrimming() {
        val indented = "val x = \"\"\"\r\n    a\r\n      b\r\n\"\"\".trimIndent()"
        assertEquals(listOf("a\n  b"), values(indented))
        assertEquals(listOf("a\""), values("val x = \"\"\"a\"\"\"\""))
        assertEquals(listOf("a"), values("val x = \"\"\"\n  >a\"\"\".trimMargin(\">\")"))
    }

    @Test
    fun collectionsWithTrailingCommas() {
        val source = "class A {\n    val x: Set<String> = setOf<String>(\n        \"a\", // first\n        \"b\",\n    )\n}"
        assertEquals(listOf("a", "b"), values(source, line = 2))
        assertEquals(emptyList<String>(), values("val x = listOf<String>()"))
    }

    @Test
    fun generatedLiteralIsRevealedByTheRuntime() {
        val text = "key $ {} \" \\ \n été"
        for (seed in 0..50) {
            val literal = kotlinLiteral(StringCipher.encrypt(text, seed)!!)
            val written = values("val x = $literal").single()
            assertEquals(text, StringDeobfuscator.reveal(written))
        }
    }
}
