package com.yara.assistant

/**
 * Central, model-independent provider router.
 * Private LM is an OpenAI-compatible endpoint; it does not imply on-device inference.
 */
object YaraProviderRouter {
    val SUPPORTED_PROVIDERS = listOf("groq", "gemini", "openai", "private")

    fun primary(
        id: String,
        groq: ProviderConfig,
        gemini: ProviderConfig,
        openai: ProviderConfig,
        privateLm: ProviderConfig
    ): ProviderConfig = when (id) {
        "gemini" -> gemini
        "openai" -> openai
        "private" -> privateLm
        else -> groq
    }

    fun fallback(
        id: String,
        groq: ProviderConfig,
        gemini: ProviderConfig,
        openai: ProviderConfig,
        privateLm: ProviderConfig
    ): ProviderConfig = when (id) {
        "private" -> when {
            groq.isConfigured() -> groq
            gemini.isConfigured() -> gemini
            openai.isConfigured() -> openai
            else -> groq
        }
        "gemini" -> when {
            groq.isConfigured() -> groq
            openai.isConfigured() -> openai
            else -> privateLm
        }
        "openai" -> when {
            groq.isConfigured() -> groq
            gemini.isConfigured() -> gemini
            else -> privateLm
        }
        else -> when {
            gemini.isConfigured() -> gemini
            openai.isConfigured() -> openai
            else -> privateLm
        }
    }

    fun suggestForTask(taskType: String): String = when (taskType.lowercase()) {
        "code", "analysis", "long" -> "openai"
        "fast", "chat", "short" -> "groq"
        "vision", "multimodal" -> "gemini"
        "private", "local", "offline" -> "private"
        else -> "groq"
    }
}

internal object YaraProviderRetryPolicy {
    fun shouldRetry(error: Throwable): Boolean {
        val message = error.message.orEmpty()
        if (listOf("billing", "payment", "quota", "insufficient funds").any {
                message.contains(it, ignoreCase = true)
            }) return false
        val status = Regex("""HTTP\s+(\d{3})""", RegexOption.IGNORE_CASE)
            .find(message)?.groupValues?.getOrNull(1)?.toIntOrNull()
        if (status != null) return status == 408 || status in 500..599
        return error is java.io.IOException
    }
}
