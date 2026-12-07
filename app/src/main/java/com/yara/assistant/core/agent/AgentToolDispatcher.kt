package com.yara.assistant.core.agent

import kotlinx.coroutines.CancellationException

sealed interface AgentToolDispatchResult {
    data class Completed(val result: AgentToolResult) : AgentToolDispatchResult
    data class ApprovalRequired(val reason: String) : AgentToolDispatchResult
    data class Blocked(val reason: String) : AgentToolDispatchResult
    data object Failed : AgentToolDispatchResult
}

/**
 * The only supported entry point for executing a registered tool.
 *
 * The host supplies an atomic approval-consumption function backed by its persistence
 * layer. If a single-use approval cannot be consumed, execution is blocked. The
 * dispatcher never interprets model output as consent.
 */
class AgentToolDispatcher(
    private val registry: AgentToolRegistry,
    private val consumeSingleUseApproval: suspend (ExactToolApproval) -> Boolean = { false }
) {
    suspend fun dispatch(
        invocation: ToolInvocation,
        approval: ExactToolApproval? = null,
        nowEpochMillis: Long
    ): AgentToolDispatchResult {
        val tool = registry.find(invocation.toolName)
            ?: return AgentToolDispatchResult.Blocked("Tool is not registered.")

        when (val authorization = AgentExecutionPolicy.authorize(
            registeredTool = tool.descriptor,
            invocation = invocation,
            approval = approval,
            nowEpochMillis = nowEpochMillis
        )) {
            is ToolAuthorization.ApprovalRequired ->
                return AgentToolDispatchResult.ApprovalRequired(authorization.reason)
            is ToolAuthorization.Denied ->
                return AgentToolDispatchResult.Blocked(authorization.reason)
            ToolAuthorization.Allowed -> Unit
        }

        val approvalRequired = tool.descriptor.requiresExplicitApproval ||
            tool.descriptor.risk == ToolRisk.SENSITIVE ||
            tool.descriptor.risk == ToolRisk.DESTRUCTIVE
        if (approvalRequired && approval?.singleUse == true &&
            !consumeSingleUseApproval(approval)
        ) {
            return AgentToolDispatchResult.Blocked("Single-use approval was already consumed or is unavailable.")
        }

        val result = try {
            tool.execute(invocation)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            return AgentToolDispatchResult.Failed
        }
        return AgentToolDispatchResult.Completed(result)
    }
}
