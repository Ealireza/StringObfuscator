package com.obfuscate.runtime

import java.util.concurrent.ConcurrentHashMap

/**
 * Turns the encrypted literals written by the Gradle plugin and by the KSP processor back into text.
 *
 * Format (written by `com.obfuscate.cipher.StringCipher`): characters of 7 bits. The first five hold a 32 bit salt,
 * the rest the UTF-8 bytes xor a key stream that starts from the salt. 7 bit characters take one byte in a dex file,
 * so a literal grows by 1/7 plus five bytes.
 */
object StringDeobfuscator {

    /** One entry per literal that ran: a literal in a loop is decoded once, and equal literals stay the same object. */
    private val revealed = ConcurrentHashMap<String, String>()

    @JvmStatic
    fun reveal(encoded: String): String {
        revealed[encoded]?.let { return it }
        val text = decode(encoded)
        return revealed.putIfAbsent(encoded, text) ?: text
    }

    private fun decode(encoded: String): String {
        var state = 0
        for (i in 0 until SALT_CHARS) state = (state shl 7) or encoded[i].code
        val bytes = ByteArray((encoded.length - SALT_CHARS) * 7 / 8)
        var buffer = 0
        var bits = 0
        var next = SALT_CHARS
        for (i in bytes.indices) {
            while (bits < 8) {
                buffer = (buffer shl 7) or encoded[next++].code
                bits += 7
            }
            bits -= 8
            state = state * 1664525 + 1013904223
            bytes[i] = ((buffer ushr bits) xor (state ushr 24)).toByte()
        }
        return String(bytes, Charsets.UTF_8)
    }

    private const val SALT_CHARS = 5
}
