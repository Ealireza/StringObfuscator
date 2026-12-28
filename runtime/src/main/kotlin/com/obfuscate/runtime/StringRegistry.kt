package com.obfuscate.runtime

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * StringRegistry - Secure string storage with AES-128 encryption.
 * 
 * Provides easy inline string obfuscation for method bodies where
 * @StringObfuscate annotation cannot reach.
 * 
 * Usage:
 * ```kotlin
 * // Initialize in Application.onCreate()
 * StringRegistry.init(context)
 * 
 * // Register strings (typically in an init block)
 * StringRegistry.register("api_key", "my_secret_key")
 * 
 * // Use anywhere with shorthand
 * val key = S["api_key"]
 * openUrl(S["instagram_url"])
 * ```
 */
object StringRegistry {
    
    private val registry = ConcurrentHashMap<String, EncryptedEntry>()
    @Volatile private var masterKey: ByteArray? = null
    @Volatile private var isInitialized = false
    private val secureRandom = SecureRandom()
    
    private data class EncryptedEntry(
        val iv: ByteArray,
        val ciphertext: ByteArray
    )
    
    /**
     * Initialize the registry with app context.
     * Derives encryption key from app signature for added security.
     * 
     * @param context Android context (Application or Activity)
     */
    @JvmStatic
    @Synchronized
    fun init(context: android.content.Context) {
        if (isInitialized) return
        
        try {
            // Derive key from app signature + package name
            val signature = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                // Modern API (Android 9+)
                val signingInfo = context.packageManager.getPackageInfo(
                    context.packageName,
                    android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES
                ).signingInfo
                signingInfo?.apkContentsSigners?.firstOrNull()?.toByteArray()
                    ?: signingInfo?.signingCertificateHistory?.firstOrNull()?.toByteArray()
                    ?: ByteArray(32)
            } else {
                // Legacy API (Android 8 and below)
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(
                    context.packageName,
                    android.content.pm.PackageManager.GET_SIGNATURES
                ).signatures?.firstOrNull()?.toByteArray() ?: ByteArray(32)
            }
            val packageBytes = context.packageName.toByteArray()
            
            masterKey = deriveKey(signature + packageBytes)
            isInitialized = true
        } catch (e: Exception) {
            // Fallback: use package name only
            masterKey = deriveKey(context.packageName.toByteArray())
            isInitialized = true
        }
    }
    
    /**
     * Initialize with a custom seed (for testing or custom key derivation).
     * 
     * @param seed Custom bytes for key derivation
     */
    @JvmStatic
    @Synchronized
    fun initWithSeed(seed: ByteArray) {
        if (isInitialized) return
        masterKey = deriveKey(seed)
        isInitialized = true
    }
    
    /**
     * Register a string for secure storage.
     * The string is immediately encrypted and the original discarded.
     * 
     * @param key Unique identifier for this string
     * @param value The sensitive string value to encrypt
     */
    @JvmStatic
    fun register(key: String, value: String) {
        ensureInitialized()
        val encrypted = encrypt(value)
        registry[key] = encrypted
    }
    
    /**
     * Register multiple strings at once.
     * 
     * @param pairs Key-value pairs to register
     */
    @JvmStatic
    fun registerAll(vararg pairs: Pair<String, String>) {
        pairs.forEach { (key, value) -> register(key, value) }
    }
    
    /**
     * Get a decrypted string by key.
     * 
     * @param key The identifier used during registration
     * @return Decrypted original string
     * @throws IllegalArgumentException if key not found
     * @throws IllegalStateException if not initialized
     */
    @JvmStatic
    operator fun get(key: String): String {
        ensureInitialized()
        val entry = registry[key] 
            ?: throw IllegalArgumentException("StringRegistry: Unknown key '$key'. Did you register it?")
        return decrypt(entry)
    }
    
    /**
     * Get a decrypted string, returning default if not found.
     * 
     * @param key The identifier
     * @param default Default value if key not found
     * @return Decrypted string or default
     */
    @JvmStatic
    fun getOrDefault(key: String, default: String): String {
        return try {
            get(key)
        } catch (e: IllegalArgumentException) {
            default
        }
    }
    
    /**
     * Check if a key is registered.
     */
    @JvmStatic
    fun contains(key: String): Boolean = registry.containsKey(key)
    
    /**
     * Get all registered keys (for debugging).
     */
    @JvmStatic
    fun keys(): Set<String> = registry.keys.toSet()
    
    /**
     * Clear all registered strings.
     * Useful for testing or security-critical cleanup.
     */
    @JvmStatic
    fun clear() {
        registry.clear()
    }
    
    // ============== Private Implementation ==============
    
    private fun ensureInitialized() {
        if (!isInitialized || masterKey == null) {
            throw IllegalStateException(
                "StringRegistry not initialized! Call StringRegistry.init(context) in Application.onCreate()"
            )
        }
    }
    
    private fun encrypt(value: String): EncryptedEntry {
        val iv = ByteArray(16).also { secureRandom.nextBytes(it) }
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(
            Cipher.ENCRYPT_MODE,
            SecretKeySpec(masterKey, "AES"),
            IvParameterSpec(iv)
        )
        val ciphertext = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        return EncryptedEntry(iv, ciphertext)
    }
    
    private fun decrypt(entry: EncryptedEntry): String {
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        cipher.init(
            Cipher.DECRYPT_MODE,
            SecretKeySpec(masterKey, "AES"),
            IvParameterSpec(entry.iv)
        )
        return String(cipher.doFinal(entry.ciphertext), Charsets.UTF_8)
    }
    
    private fun deriveKey(seed: ByteArray): ByteArray {
        // SHA-256 hash, take first 16 bytes for AES-128
        return MessageDigest.getInstance("SHA-256")
            .digest(seed)
            .sliceArray(0 until 16)
    }
}

/**
 * Shorthand alias for StringRegistry.
 * 
 * Usage:
 * ```kotlin
 * val apiKey = S["api_key"]
 * openUrl(S["instagram_url"])
 * ```
 */
typealias S = StringRegistry
