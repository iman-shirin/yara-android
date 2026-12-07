package com.yara.assistant.core.agent

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AgentExecutionPolicyTest {
    private val now = 1_800_000_000_000L

    @Test
    fun unknownToolsAreDenied() {
        val result = AgentExecutionPolicy.authorize(
            registeredTool = null,
            invocation = ToolInvocation("device.wipe", "{}"),
            approval = null,
            nowEpochMillis = now
        )
        assertTrue(result is ToolAuthorization.Denied)
    }

    @Test
    fun readOnlyRegisteredToolCanRunWithoutApproval() {
        val result = AgentExecutionPolicy.authorize(
            registeredTool = ToolDescriptor("memory.search", ToolRisk.READ_ONLY),
            invocation = ToolInvocation("memory.search", """{"query":"notes"}"""),
            approval = null,
            nowEpochMillis = now
        )
        assertEquals(ToolAuthorization.Allowed, result)
    }

    @Test
    fun sensitiveToolRequiresApprovalBoundToExactArguments() {
        val invocation = ToolInvocation("device.send_message", """{"to":"+10000000000","body":"hello"}""")
        val approval = ExactToolApproval(
            toolName = invocation.toolName,
            argumentsSha256 = AgentExecutionPolicy.sha256(invocation.canonicalArguments),
            expiresAtEpochMillis = now + 30_000
        )
        assertEquals(
            ToolAuthorization.Allowed,
            AgentExecutionPolicy.authorize(
                ToolDescriptor(invocation.toolName, ToolRisk.SENSITIVE),
                invocation,
                approval,
                now
            )
        )
        val changed = invocation.copy(canonicalArguments = """{"to":"+10000000000","body":"send money"}""")
        assertTrue(
            AgentExecutionPolicy.authorize(
                ToolDescriptor(invocation.toolName, ToolRisk.SENSITIVE),
                changed,
                approval,
                now
            ) is ToolAuthorization.Denied
        )
    }

    @Test
    fun expiredAndWrongToolApprovalsAreDenied() {
        val invocation = ToolInvocation("files.delete", """{"path":"draft.txt"}""")
        val expired = ExactToolApproval(
            invocation.toolName,
            AgentExecutionPolicy.sha256(invocation.canonicalArguments),
            now - 1
        )
        assertTrue(
            AgentExecutionPolicy.authorize(
                ToolDescriptor(invocation.toolName, ToolRisk.DESTRUCTIVE),
                invocation,
                expired,
                now
            ) is ToolAuthorization.Denied
        )
        val wrongTool = expired.copy(
            toolName = "files.read",
            expiresAtEpochMillis = now + 1000
        )
        assertTrue(
            AgentExecutionPolicy.authorize(
                ToolDescriptor(invocation.toolName, ToolRisk.DESTRUCTIVE),
                invocation,
                wrongTool,
                now
            ) is ToolAuthorization.Denied
        )
    }

    @Test
    fun lowImpactToolCanOptIntoApproval() {
        val result = AgentExecutionPolicy.authorize(
            ToolDescriptor("calendar.create_draft", ToolRisk.LOW_IMPACT, requiresExplicitApproval = true),
            ToolInvocation("calendar.create_draft", """{"title":"Draft"}"""),
            null,
            now
        )
        assertTrue(result is ToolAuthorization.ApprovalRequired)
    }
    @Test
    fun approvalIsExpiredAtItsExactExpiryBoundary() {
        val invocation = ToolInvocation("files.delete", """{"path":"draft.txt"}""")
        val approval = ExactToolApproval(
            invocation.toolName,
            AgentExecutionPolicy.sha256(invocation.canonicalArguments),
            now
        )
        assertTrue(
            AgentExecutionPolicy.authorize(
                ToolDescriptor(invocation.toolName, ToolRisk.DESTRUCTIVE),
                invocation,
                approval,
                now
            ) is ToolAuthorization.Denied
        )
    }

    @Test
    fun sensitiveApprovalCannotBeReusable() {
        val invocation = ToolInvocation("device.send_message", """{"to":"contact","text":"hello"}""")
        val reusable = ExactToolApproval(
            invocation.toolName,
            AgentExecutionPolicy.sha256(invocation.canonicalArguments),
            now + 30_000,
            singleUse = false
        )
        assertTrue(
            AgentExecutionPolicy.authorize(
                ToolDescriptor(invocation.toolName, ToolRisk.SENSITIVE),
                invocation,
                reusable,
                now
            ) is ToolAuthorization.Denied
        )
    }

    @Test
    fun malformedApprovalDigestIsDenied() {
        val invocation = ToolInvocation("files.delete", """{"path":"draft.txt"}""")
        val malformed = ExactToolApproval(
            invocation.toolName,
            "not-a-sha256",
            now + 30_000
        )
        assertTrue(
            AgentExecutionPolicy.authorize(
                ToolDescriptor(invocation.toolName, ToolRisk.DESTRUCTIVE),
                invocation,
                malformed,
                now
            ) is ToolAuthorization.Denied
        )
    }

}
