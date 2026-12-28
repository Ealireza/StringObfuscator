package com.obfuscate.sample

import com.obfuscate.annotation.StringObfuscate

/** Placeholder values. A real secret does not belong in an app at all. */
@StringObfuscate
object ApiConfig {
    const val API_KEY = "example_api_key_replace_with_yours"
    val baseUrl = "https://api.example.com/v2"
    val endpoints = listOf("/users", "/posts")
}
