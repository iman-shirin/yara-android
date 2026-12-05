package com.yara.assistant

/** Pure privacy rules for provider fallback; no Android dependencies. */
object YaraProviderPrivacy {
    fun shouldAttemptFallback(
        primaryId: String,
        secondaryId: String,
        secondaryConfigured: Boolean,
        fallbackEnabled: Boolean,
        privateAllowCloudFallback: Boolean,
        errorRetryable: Boolean
    ): Boolean {
        if (!errorRetryable || !fallbackEnabled || !secondaryConfigured || secondaryId == primaryId) return false
        if (primaryId == "private" && isCloudProvider(secondaryId) && !privateAllowCloudFallback) return false
        return true
    }

    fun isCloudProvider(id: String): Boolean = id in setOf("groq", "gemini", "openai")
}
