package com.obfuscate.runtime

import android.util.Base64
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Ultra-fast runtime deobfuscator for string values.
 * 
 * Supports two modes:
 * - Legacy (XOR + shuffle): For backward compatibility
 * - AES-128-CBC: For stronger encryption
 * 
 * The generated code determines which method to use.
 */
object StringDeobfuscator {

    // ==================== AES Mode (New) ====================
    
    /**
     * Deobfuscates an AES-encrypted string.
     * 
     * @param data Combined IV (16 bytes) + ciphertext
     * @param keyHash Hash of the encryption key for verification
     * @return Original string value
     */
    @JvmStatic
    fun decryptAES(data: ByteArray, keyHash: Int): String {
        val iv = data.sliceArray(0 until 16)
        val ciphertext = data.sliceArray(16 until data.size)
        val key = getAESKey(keyHash)
        
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(iv))
        return String(cipher.doFinal(ciphertext), Charsets.UTF_8)
    }
    
    /**
     * Deobfuscates from Base64 encoded AES data.
     */
    @JvmStatic
    fun decryptAESBase64(encoded: String, keyHash: Int): String {
        val data = Base64.decode(encoded, Base64.DEFAULT)
        return decryptAES(data, keyHash)
    }
    
    // Key cache for performance
    private val keyCache = mutableMapOf<Int, ByteArray>()
    
    private fun getAESKey(keyHash: Int): ByteArray {
        return keyCache.getOrPut(keyHash) {
            // Key is embedded in generated code, this is just for the hash check
            // The actual key derivation happens at compile time
            generateKeyFromHash(keyHash)
        }
    }
    
    private fun generateKeyFromHash(hash: Int): ByteArray {
        // Derive a 16-byte key from the hash
        // This matches the key generation in the processor
        val hashBytes = hash.toString().toByteArray()
        return MessageDigest.getInstance("SHA-256")
            .digest(hashBytes)
            .sliceArray(0 until 16)
    }

    // ==================== Legacy Mode (XOR + Shuffle) ====================

    /**
     * Deobfuscates a Base64-encoded, XOR-encrypted string.
     * Kept for backward compatibility with existing generated code.
     *
     * @param encoded Base64-encoded obfuscated string
     * @param xorKey XOR key used during obfuscation
     * @return Original string value
     */
    @JvmStatic
    fun deobfuscate(encoded: String, xorKey: Byte): String {
        val bytes = Base64.decode(encoded, Base64.DEFAULT)
        return deobfuscateInPlace(bytes, xorKey)
    }

    /**
     * Deobfuscates from raw byte array using legacy XOR method.
     *
     * @param encoded Raw obfuscated bytes (will be modified in-place)
     * @param xorKey XOR key used during obfuscation
     * @return Original string value
     */
    @JvmStatic
    fun deobfuscateFast(encoded: ByteArray, xorKey: Byte): String {
        val workingCopy = encoded.copyOf()
        return deobfuscateInPlace(workingCopy, xorKey)
    }

    /**
     * Legacy in-place deobfuscation (XOR + bit unshuffle).
     */
    @JvmStatic
    fun deobfuscateInPlace(bytes: ByteArray, xorKey: Byte): String {
        for (i in bytes.indices) {
            val b = bytes[i].toInt() and 0xFF
            val unshuffled = ((b shr 3) or (b shl 5)) and 0xFF
            bytes[i] = (unshuffled xor xorKey.toInt()).toByte()
        }
        return String(bytes, Charsets.UTF_8)
    }

    /**
     * Memory-efficient legacy version with reusable buffer.
     * WARNING: Not thread-safe!
     */
    @JvmStatic
    fun deobfuscateFastBuffered(encoded: ByteArray, xorKey: Byte, buffer: ByteArray): String {
        require(buffer.size >= encoded.size) { "Buffer too small" }
        encoded.copyInto(buffer, 0, 0, encoded.size)
        
        for (i in 0 until encoded.size) {
            val b = buffer[i].toInt() and 0xFF
            val unshuffled = ((b shr 3) or (b shl 5)) and 0xFF
            buffer[i] = (unshuffled xor xorKey.toInt()).toByte()
        }
        
        return String(buffer, 0, encoded.size, Charsets.UTF_8)
    }
    
    /**
     * Simple decrypt for bytecode-transformed strings.
     * Used by the bytecode plugin for inline string obfuscation.
     * 
     * Format: Base64(encrypted-bytes + seed-byte(4) + key-byte)
     * The last 5 bytes are: 4 seed bytes + 1 key byte
     */
    @JvmStatic
    fun decrypt(encoded: String): String {
        if (encoded.isEmpty()) return encoded
        
        val bytes = Base64.decode(encoded, Base64.DEFAULT)
        if (bytes.size < 6) return "" // Minimum: 1 data + 4 seed + 1 key
        
        // Last byte is the XOR key
        val key = bytes.last()
        // Previous 4 bytes are the seed
        val seedBytes = bytes.sliceArray(bytes.size - 5 until bytes.size - 1)
        val seed = ((seedBytes[0].toInt() and 0xFF) shl 24) or
                   ((seedBytes[1].toInt() and 0xFF) shl 16) or
                   ((seedBytes[2].toInt() and 0xFF) shl 8) or
                   (seedBytes[3].toInt() and 0xFF)
        val data = bytes.sliceArray(0 until bytes.size - 5)
        
        // XOR decrypt with position-based salt (reverse of encryption)
        for (i in data.indices) {
            val salt = ((i * 7 + seed) and 0xFF).toByte()
            data[i] = (data[i].toInt() xor key.toInt() xor salt.toInt()).toByte()
        }
        
        return String(data, Charsets.UTF_8)
    }
    
    /**
     * Encrypt a string (for testing/debugging purposes).
     * This is normally done at compile time.
     */
    @JvmStatic
    fun encrypt(value: String): String {
        if (value.isEmpty()) return value
        
        val key = (System.nanoTime() and 0xFF).toByte()
        val bytes = value.toByteArray(Charsets.UTF_8)
        
        // XOR encrypt
        for (i in bytes.indices) {
            bytes[i] = (bytes[i].toInt() xor key.toInt()).toByte()
        }
        
        // Append key
        val result = bytes + key
        return Base64.encodeToString(result, Base64.NO_WRAP)
    }
}
