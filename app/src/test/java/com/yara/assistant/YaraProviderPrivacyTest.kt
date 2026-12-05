package com.yara.assistant

import java.io.IOException
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class YaraProviderPrivacyTest {
    @Test fun private_primary_blocks_cloud_fallback_by_default() {
        assertFalse(YaraProviderPrivacy.shouldAttemptFallback("private", "groq", true, true, false, true))
        assertFalse(YaraProviderPrivacy.shouldAttemptFallback("private", "openai", true, true, false, true))
    }
    @Test fun private_primary_allows_cloud_fallback_only_after_opt_in() {
        assertTrue(YaraProviderPrivacy.shouldAttemptFallback("private", "groq", true, true, true, true))
    }
    @Test fun fallback_requires_enabled_and_configured_secondary() {
        assertFalse(YaraProviderPrivacy.shouldAttemptFallback("groq", "gemini", true, false, false, true))
        assertFalse(YaraProviderPrivacy.shouldAttemptFallback("groq", "gemini", false, true, false, true))
        assertFalse(YaraProviderPrivacy.shouldAttemptFallback("groq", "groq", true, true, false, true))
    }
    @Test fun cloud_fallback_can_be_used_for_cloud_primary() {
        assertTrue(YaraProviderPrivacy.shouldAttemptFallback("groq", "gemini", true, true, false, true))
    }
    @Test fun retry_policy_excludes_auth_billing_quota_and_rate_limit() {
        listOf(401, 402, 403, 429).forEach { code ->
            assertFalse(YaraProviderRetryPolicy.shouldRetry(IOException("HTTP $code: rejected")))
        }
        assertFalse(YaraProviderRetryPolicy.shouldRetry(IOException("provider quota exhausted")))
        assertFalse(YaraProviderRetryPolicy.shouldRetry(IOException("billing issue")))
    }
    @Test fun retry_policy_allows_network_timeout_and_server_errors() {
        assertTrue(YaraProviderRetryPolicy.shouldRetry(IOException("network timeout")))
        assertTrue(YaraProviderRetryPolicy.shouldRetry(IOException("HTTP 408: timeout")))
        assertTrue(YaraProviderRetryPolicy.shouldRetry(IOException("HTTP 503: unavailable")))
        assertFalse(YaraProviderRetryPolicy.shouldRetry(IllegalStateException("unknown failure")))
    }
}
