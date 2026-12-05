package com.yara.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class YaraProviderRouterTest {
    private val groq = ProviderConfig("groq", "Groq", "https://api.groq.com/openai/v1", "llama", "gkey")
    private val gemini = ProviderConfig("gemini", "Gemini", "https://generativelanguage.googleapis.com/v1beta/openai/", "gemini", "mkey")
    private val openai = ProviderConfig("openai", "OpenAI", "https://api.openai.com/v1", "gpt-4o-mini", "okey")
    private val privateLm = ProviderConfig("private", "Private LM", "http://127.0.0.1:11434/v1", "llama3.2", "")

    @Test fun primary_selects_all_supported_providers() {
        assertEquals("groq", YaraProviderRouter.primary("groq", groq, gemini, openai, privateLm).id)
        assertEquals("gemini", YaraProviderRouter.primary("gemini", groq, gemini, openai, privateLm).id)
        assertEquals("openai", YaraProviderRouter.primary("openai", groq, gemini, openai, privateLm).id)
        assertEquals("private", YaraProviderRouter.primary("private", groq, gemini, openai, privateLm).id)
    }

    @Test fun private_provider_does_not_require_an_api_key() {
        assertTrue(privateLm.isConfigured())
        assertFalse(privateLm.copy(baseUrl = "").isConfigured())
        assertFalse(privateLm.copy(model = "").isConfigured())
    }

    @Test fun fallback_uses_only_configured_alternatives() {
        assertEquals("gemini", YaraProviderRouter.fallback("groq", groq, gemini, openai, privateLm).id)
        val unavailable = gemini.copy(apiKey = "").let { missingGemini ->
            YaraProviderRouter.fallback("groq", groq, missingGemini, openai.copy(apiKey = ""), privateLm)
        }
        assertEquals("none", unavailable.id)
        assertFalse(unavailable.isConfigured())
    }

    @Test fun private_primary_prefers_configured_cloud_only() {
        assertEquals("groq", YaraProviderRouter.fallback("private", groq, gemini, openai, privateLm).id)
        val noCloud = YaraProviderRouter.fallback(
            "private", groq.copy(apiKey = ""), gemini.copy(apiKey = ""),
            openai.copy(apiKey = ""), privateLm
        )
        assertEquals("none", noCloud.id)
    }

    @Test fun task_hints_are_stable() {
        assertEquals("groq", YaraProviderRouter.suggestForTask("chat"))
        assertEquals("openai", YaraProviderRouter.suggestForTask("code"))
        assertEquals("gemini", YaraProviderRouter.suggestForTask("vision"))
        assertEquals("private", YaraProviderRouter.suggestForTask("local"))
    }
}
