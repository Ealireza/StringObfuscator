# Lets R8 drop the decryption when nobody uses the result, for example the arguments of stripped Log calls.
-assumenosideeffects class com.obfuscate.runtime.StringDeobfuscator {
    public static java.lang.String reveal(java.lang.String);
}
