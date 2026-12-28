package com.obfuscate.cipher

/**
 * Build-time counterpart of `com.obfuscate.runtime.StringDeobfuscator`, which describes the format.
 * Compiled into the Gradle plugin and into the KSP processor.
 */
internal object StringCipher {

    /** The largest constant a class file can hold. */
    private const val MAX_CONSTANT_BYTES = 65535

    /**
     * The same text and seed always give the same result.
     * Null when the text cannot be encrypted: it is not valid UTF-16, or the result is too long for a class file.
     */
    fun encrypt(text: String, seed: Int): String? {
        val bytes = text.toByteArray(Charsets.UTF_8)
        if (String(bytes, Charsets.UTF_8) != text) return null // a lone surrogate would become '?'

        val salt = salt(text, seed)
        val out = StringBuilder(5 + (bytes.size * 8 + 6) / 7)
        for (shift in 28 downTo 0 step 7) out.append(((salt ushr shift) and 0x7F).toChar())

        var state = salt
        var buffer = 0
        var bits = 0
        for (byte in bytes) {
            state = state * 1664525 + 1013904223
            buffer = (buffer shl 8) or ((byte.toInt() xor (state ushr 24)) and 0xFF)
            bits += 8
            while (bits >= 7) {
                bits -= 7
                out.append(((buffer ushr bits) and 0x7F).toChar())
            }
        }
        if (bits > 0) out.append(((buffer shl (7 - bits)) and 0x7F).toChar())

        val size = out.length + out.count { it.code == 0 } // class files write U+0000 as two bytes
        return if (size <= MAX_CONSTANT_BYTES) out.toString() else null
    }

    private fun salt(text: String, seed: Int): Int {
        var hash = seed
        for (char in text) hash = (hash xor char.code) * 0x01000193
        hash = (hash xor (hash ushr 16)) * 0x45D9F3B
        return hash xor (hash ushr 16)
    }
}
