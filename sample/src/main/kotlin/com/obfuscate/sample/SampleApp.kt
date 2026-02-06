package com.obfuscate.sample

import android.app.Application
import com.obfuscate.runtime.S
import com.obfuscate.runtime.StringRegistry

/**
 * Sample Application class demonstrating StringRegistry initialization.
 * 
 * StringRegistry must be initialized before any strings are accessed.
 * The best place is Application.onCreate().
 */
class SampleApp : Application() {
    
    override fun onCreate() {
        super.onCreate()
        
        // Step 1: Initialize StringRegistry with app context
        // This derives encryption key from your app's signature
        StringRegistry.init(this)
        
        // Step 2: Register sensitive strings for inline obfuscation
        // These can be used anywhere with S["key"] syntax
        StringRegistry.registerAll(
            // API URLs
            "instagram_url" to "https://www.instagram.com/your_app/",
            "telegram_url" to "https://t.me/your_app",
            "api_base_url" to "https://api.example.com/v2",
            
            // Sensitive keys (use these with S["key"] in code)
            "api_key" to "your_super_secret_api_key_here",
            "encryption_key" to "32_char_encryption_key_here!!!!",
            
            // Feature flags or settings
            "premium_package" to "com.example.premium",
            "ad_unit_id" to "ca-app-pub-xxxxx/yyyyy"
        )
    }
}

/**
 * Object containing sensitive strings registered at app startup.
 * 
 * Alternative approach: register strings in a dedicated object's init block.
 */
object InlineSecrets {
    init {
        // Make sure this runs after StringRegistry.init()!
        // Consider using lazy registration or checking isInitialized
    }
    
    // Convenient accessors
    val instagramUrl get() = S["instagram_url"]
    val telegramUrl get() = S["telegram_url"]
    val apiKey get() = S["api_key"]
}
