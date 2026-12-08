package com.yara.assistant.core.agent

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AgentToolOutputLimiterTest {
    @Test
    fun leavesShortOutputUnchanged() {
        assertEquals("نتیجه", AgentToolOutputLimiter.limit("نتیجه", 20))
    }

    @Test
    fun truncatesLongOutputWithinConfiguredLimit() {
        val result = AgentToolOutputLimiter.limit("x".repeat(200), 80)
        assertTrue(result.length <= 80)
        assertTrue(result.contains("ادامه خروجی"))
        assertFalse(result.startsWith("x".repeat(200)))
    }

    @Test
    fun usesPlainPrefixWhenLimitIsShorterThanNotice() {
        assertEquals("abc", AgentToolOutputLimiter.limit("abcdefgh", 3))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsNonPositiveLimit() {
        AgentToolOutputLimiter.limit("text", 0)
    }
}
