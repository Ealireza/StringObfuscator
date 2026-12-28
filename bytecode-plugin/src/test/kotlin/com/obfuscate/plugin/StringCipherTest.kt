package com.obfuscate.plugin

import com.obfuscate.cipher.StringCipher
import com.obfuscate.runtime.StringDeobfuscator
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class StringCipherTest {

    private fun roundTrip(text: String, seed: Int) =
        StringDeobfuscator.reveal(assertNotNull(StringCipher.encrypt(text, seed)))

    @Test
    fun `every length and script comes back`() {
        val random = Random(1)
        val alphabet = ("abc XYZ/:.%$\"\\\nسلام‌پ中🦜" + Char(0)).codePoints().toArray()
        repeat(5000) {
            val length = random.nextInt(0, 40)
            val text = buildString { repeat(length) { appendCodePoint(alphabet.random(random)) } }
            assertEquals(text, roundTrip(text, random.nextInt()))
        }
    }

    @Test
    fun `only 7 bit characters are written`() {
        assertTrue(StringCipher.encrypt("سلام", 5)!!.all { it.code < 128 })
    }

    @Test
    fun `what cannot come back is refused`() {
        assertNull(StringCipher.encrypt("a" + Char(0xD83E), 1), "lone surrogate")
        assertNull(StringCipher.encrypt("x".repeat(60000), 1), "too long for a class file")
    }

    @Test
    fun `equal texts are equal, short different texts never collide`() {
        val seen = HashMap<String, String>()
        for (a in 0..127) for (b in 0..127) {
            val text = "${Char(a)}${Char(b)}"
            assertNull(seen.put(StringCipher.encrypt(text, 7)!!, text))
        }
        assertNotEquals(StringCipher.encrypt("same", 1), StringCipher.encrypt("same", 2))
        assertSame(roundTrip("same", 1), roundTrip("same", 1))
    }
}
