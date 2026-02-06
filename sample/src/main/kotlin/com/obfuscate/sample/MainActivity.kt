package com.obfuscate.sample

import android.os.Bundle
import android.util.Log
import androidx.appcompat.app.AppCompatActivity
import com.obfuscate.runtime.S
import com.obfuscate.runtime.StringRegistry

/**
 * Sample MainActivity demonstrating all three layers of string obfuscation.
 */
class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        Log.d(TAG, "=".repeat(50))
        Log.d(TAG, "STRING OBFUSCATOR DEMO")
        Log.d(TAG, "=".repeat(50))

        // =====================================================
        // LAYER 1: KSP Annotation (@StringObfuscate)
        // =====================================================
        // Strings in annotated objects/classes are obfuscated at compile time.
        // Use the generated *Obfuscated class with getter methods.
        
        Log.d(TAG, "\n📦 LAYER 1: KSP Annotation")
        Log.d(TAG, "  Original: ApiConfig.API_KEY = ${ApiConfig.API_KEY}")
        
        // After running KSP, uncomment this:
        // Log.d(TAG, "  Obfuscated: ${ApiConfigObfuscated.getApiKey()}")

        // =====================================================
        // LAYER 2: StringRegistry (Inline Support)
        // =====================================================
        // For strings in method bodies that @StringObfuscate can't reach.
        // Use S["key"] syntax anywhere in your code.
        
        Log.d(TAG, "\n📝 LAYER 2: StringRegistry (Inline)")
        
        // These strings were registered in SampleApp.onCreate()
        val apiUrl = S["api_base_url"]
        val apiKey = S["api_key"]
        
        Log.d(TAG, "  S[\"api_base_url\"] = $apiUrl")
        Log.d(TAG, "  S[\"api_key\"] = $apiKey")
        
        // You can also use the accessor pattern
        Log.d(TAG, "  InlineSecrets.instagramUrl = ${InlineSecrets.instagramUrl}")

        // =====================================================
        // LAYER 3: Bytecode Plugin (Automatic)
        // =====================================================
        // With the bytecode plugin, even inline strings like this are encrypted!
        // No changes to your code needed.
        
        Log.d(TAG, "\n🔒 LAYER 3: Bytecode Plugin (Automatic)")
        
        // These inline strings will be automatically encrypted by the bytecode plugin
        // when building a release APK with the plugin enabled.
        val inlineSecret = "This string is automatically encrypted in release builds!"
        val anotherSecret = "No annotation or S[] needed - just write normal code"
        
        Log.d(TAG, "  Inline string 1: $inlineSecret")
        Log.d(TAG, "  Inline string 2: $anotherSecret")

        // =====================================================
        // VERIFICATION
        // =====================================================
        Log.d(TAG, "\n✅ VERIFICATION")
        Log.d(TAG, "  To verify obfuscation, build a release APK and:")
        Log.d(TAG, "  1. Use 'jadx' to decompile: jadx app-release.apk")
        Log.d(TAG, "  2. Search for original strings - they should NOT appear!")
        Log.d(TAG, "  3. You'll see Base64 encoded data instead")
        
        Log.d(TAG, "\n" + "=".repeat(50))
    }

    companion object {
        private const val TAG = "StringObfuscator"
    }
}
