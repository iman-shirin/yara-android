package com.yara.assistant.core.agent

import java.security.MessageDigest

/**
 * Fail-closed authorization boundary for agent tool execution.
 *
 * This class does not execute tools and does not persist approvals. The host app must
 * obtain a fresh, explicit user approval for the exact tool + exact arguments before
 * calling a sensitive tool. Never treat a previous approval as blanket permission.
 */
enum class ToolRisk {
    READ_ONLY,
    LOW_IMPACT,
    SENSITIVE,
    DESTRUCTIVE
}

data class ToolDescriptor(
    val name: String,
    val risk: ToolRisk,
    /** Require approval even for a low-impact operation. */
    val requiresExplicitApproval: Boolean = false,
    /** Human-readable capability description; never treat it as executable instructions. */
    val description: String = "",
    /** JSON Schema object for deterministic argument validation by the host/tool. */
    val inputSchemaJson: String = """{"type":"object","additionalProperties":false,"properties":{}}"""
)

data class ToolInvocation(
    val toolName: String,
    /** Canonical serialized arguments. The caller must canonicalize deterministically. */
    val canonicalArguments: String
)

data class ExactToolApproval(
    val toolName: String,
    /** Lowercase hexadecimal SHA-256 of canonicalArguments. */
    val argumentsSha256: String,
    val expiresAtEpochMillis: Long,
    /** Sensitive approvals should normally be single-use. */
    val singleUse: Boolean = true
)

sealed interface ToolAuthorization {
    data object Allowed : ToolAuthorization
    data class ApprovalRequired(val reason: String) : ToolAuthorization
    data class Denied(val reason: String) : ToolAuthorization
}

object AgentExecutionPolicy {
    /**
     * Unknown tools are denied. Sensitive/destructive tools always require a matching,
     * unexpired, argument-bound approval. The caller must consume single-use approvals
     * atomically after successful authorization.
     */
    fun authorize(
        registeredTool: ToolDescriptor?,
        invocation: ToolInvocation,
        approval: ExactToolApproval?,
        nowEpochMillis: Long
    ): ToolAuthorization {
        if (registeredTool == null) {
            return ToolAuthorization.Denied("Tool is not registered.")
        }
        if (registeredTool.name != invocation.toolName) {
            return ToolAuthorization.Denied("Invocation does not match the registered tool.")
        }

        val requiresApproval = registeredTool.requiresExplicitApproval ||
            registeredTool.risk == ToolRisk.SENSITIVE ||
            registeredTool.risk == ToolRisk.DESTRUCTIVE

        if (!requiresApproval) return ToolAuthorization.Allowed

        if (approval == null) {
            return ToolAuthorization.ApprovalRequired("Explicit approval is required.")
        }
        if (approval.toolName != invocation.toolName) {
            return ToolAuthorization.Denied("Approval is for a different tool.")
        }
        if (approval.expiresAtEpochMillis <= nowEpochMillis) {
            return ToolAuthorization.Denied("Approval has expired.")
        }
        if (registeredTool.risk == ToolRisk.SENSITIVE ||
            registeredTool.risk == ToolRisk.DESTRUCTIVE
        ) {
            if (!approval.singleUse) {
                return ToolAuthorization.Denied("Sensitive approvals must be single-use.")
            }
        }
        if (!approval.argumentsSha256.matches(Regex("[0-9a-fA-F]{64}")) ||
            !constantTimeEquals(
                approval.argumentsSha256.lowercase(),
                sha256(invocation.canonicalArguments)
            )
        ) {
            return ToolAuthorization.Denied("Approval does not match these exact arguments.")
        }
        return ToolAuthorization.Allowed
    }

    fun sha256(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun constantTimeEquals(left: String, right: String): Boolean {
        if (left.length != right.length) return false
        var difference = 0
        for (index in left.indices) {
            difference = difference or (left[index].code xor right[index].code)
        }
        return difference == 0
    }
}
