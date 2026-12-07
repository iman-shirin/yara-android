package com.yara.assistant

import android.content.Context

data class ProviderConfig(val id: String, val name: String, val baseUrl: String, val model: String, val apiKey: String) {
    fun isConfigured(): Boolean = if (id == "private") baseUrl.isNotBlank() && model.isNotBlank()
        else baseUrl.isNotBlank() && model.isNotBlank() && apiKey.isNotBlank()
 }

class YaraPreferences(context: Context) {
    private val preferences = context.getSharedPreferences("yara_settings", Context.MODE_PRIVATE)
    private val secureSecrets = SecureSecretStore(context.applicationContext)

    private fun legacyKey(): String {
        val current = secureSecrets.read("groq_api_key")
        if (current.isNotBlank()) return current
        val oldEncrypted = secureSecrets.read("api_key")
        val oldPlain = preferences.getString("key", "").orEmpty()
        val old = oldEncrypted.ifBlank { oldPlain }
        if (old.isNotBlank()) {
            secureSecrets.write("groq_api_key", old)
            secureSecrets.write("api_key", "")
            check(preferences.edit().remove("key").commit()) { "Could not remove the legacy plaintext API key" }
        }
        return old
    }

    val groq: ProviderConfig get() = ProviderConfig(
        "groq", "Groq",
        preferences.getString("base", "https://api.groq.com/openai/v1") ?: "https://api.groq.com/openai/v1",
        preferences.getString("model", "openai/gpt-oss-120b") ?: "openai/gpt-oss-120b",
        legacyKey()
    )

    val gemini: ProviderConfig get() = ProviderConfig(
        "gemini", "Google Gemini",
        preferences.getString("gemini_base", "https://generativelanguage.googleapis.com/v1beta/openai/") ?: "https://generativelanguage.googleapis.com/v1beta/openai/",
        preferences.getString("gemini_model", "gemini-3.8-flash") ?: "gemini-3.8-flash",
        secureSecrets.read("gemini_api_key")
    )

    val openai: ProviderConfig get() = ProviderConfig(
        "openai", "OpenAI",
        preferences.getString("openai_base", "https://api.openai.com/v1") ?: "https://api.openai.com/v1",
        preferences.getString("openai_model", "gpt-4o-mini") ?: "gpt-4o-mini",
        secureSecrets.read("openai_api_key")
    )
    val privateLm: ProviderConfig get() = ProviderConfig(
        "private", "Private LM",
        preferences.getString("private_base", "http://127.0.0.1:11434/v1") ?: "http://127.0.0.1:11434/v1",
        preferences.getString("private_model", "llama3.2") ?: "llama3.2",
        secureSecrets.read("private_api_key")
    )

    val fallbackEnabled: Boolean get() = preferences.getBoolean("fallback_enabled", false)
    val privateAllowCloudFallback: Boolean get() = preferences.getBoolean("private_allow_cloud_fallback", false)
    val shareMemoriesWithProviders: Boolean get() = preferences.getBoolean("share_memories_with_providers", false)
    val remoteSpeechRecognitionAllowed: Boolean get() = preferences.getBoolean("remote_speech_recognition_allowed", false)
    val primaryProviderId: String get() = preferences.getString("primary_provider", "groq")
        ?.takeIf { it in YaraProviderRouter.SUPPORTED_PROVIDERS } ?: "groq"
    val primaryProvider: ProviderConfig get() = YaraProviderRouter.primary(primaryProviderId, groq, gemini, openai, privateLm)
    val fallbackProvider: ProviderConfig get() = YaraProviderRouter.fallback(primaryProviderId, groq, gemini, openai, privateLm)
    val baseUrl: String get() = primaryProvider.baseUrl
    val model: String get() = primaryProvider.model
    val apiKey: String get() = primaryProvider.apiKey

    fun saveProviders(
        groqBase: String, groqModel: String, groqKey: String,
        geminiBase: String, geminiModel: String, geminiKey: String,
        openaiBase: String, openaiModel: String, openaiKey: String,
        privateBase: String, privateModel: String, privateKey: String,
        fallback: Boolean, primaryProviderId: String,
        privateAllowCloudFallback: Boolean,
        shareMemories: Boolean = shareMemoriesWithProviders,
        remoteSpeechRecognition: Boolean = remoteSpeechRecognitionAllowed
    ) {
        require(groqBase.startsWith("https://", true)) { "نشانی Groq باید با HTTPS شروع شود." }
        require(groqModel.isNotBlank()) { "نام مدل Groq خالی است." }
        require(geminiBase.startsWith("https://", true)) { "نشانی Gemini باید با HTTPS شروع شود." }
        require(geminiModel.isNotBlank()) { "نام مدل Gemini خالی است." }
        require(openaiBase.startsWith("https://", true)) { "نشانی OpenAI باید با HTTPS شروع شود." }
        require(openaiModel.isNotBlank()) { "نام مدل OpenAI خالی است." }
        val normalizedPrivateBase = privateBase.trim()
        PrivateEndpointPolicy.validationError(normalizedPrivateBase)?.let { message ->
            throw IllegalArgumentException(message)
        }
        if (!BuildConfig.DEBUG && normalizedPrivateBase.startsWith("http://", true)) {
            throw IllegalArgumentException("نسخهٔ انتشار فقط اتصال HTTPS به Private LM را می‌پذیرد.")
        }
        require(privateModel.isNotBlank()) { "نام مدل Private LM خالی است." }
        require(primaryProviderId in YaraProviderRouter.SUPPORTED_PROVIDERS) { "سرویس اصلی معتبر نیست." }

        secureSecrets.write("groq_api_key", groqKey.trim())
        secureSecrets.write("gemini_api_key", geminiKey.trim())
        secureSecrets.write("openai_api_key", openaiKey.trim())
        secureSecrets.write("private_api_key", privateKey.trim())
        check(preferences.edit()
            .putString("base", groqBase.trim()).putString("model", groqModel.trim())
            .putString("gemini_base", geminiBase.trim()).putString("gemini_model", geminiModel.trim())
            .putString("openai_base", openaiBase.trim()).putString("openai_model", openaiModel.trim())
            .putString("private_base", normalizedPrivateBase).putString("private_model", privateModel.trim())
            .putBoolean("fallback_enabled", fallback)
            .putBoolean("private_allow_cloud_fallback", privateAllowCloudFallback)
            .putBoolean("share_memories_with_providers", shareMemories)
            .putBoolean("remote_speech_recognition_allowed", remoteSpeechRecognition)
            .putString("primary_provider", primaryProviderId).remove("key").commit()) {
            "Could not persist provider settings"
        }
    }

    fun save(base: String, model: String, key: String) =
        saveProviders(
            base, model, key,
            gemini.baseUrl, gemini.model, gemini.apiKey,
            openai.baseUrl, openai.model, openai.apiKey,
            privateLm.baseUrl, privateLm.model, privateLm.apiKey,
            fallbackEnabled, primaryProviderId, privateAllowCloudFallback, shareMemoriesWithProviders
        )
}
