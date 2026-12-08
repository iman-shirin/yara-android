package com.rosha.assistant.engine

data class RoshaTurn(val id: String, val userText: String)
data class RoshaToolCall(val id: String, val name: String, val canonicalArguments: String)

sealed interface RoshaDecision {
    data class Answer(val text: String) : RoshaDecision
    data class CallTool(val call: RoshaToolCall) : RoshaDecision
    data class NeedApproval(val call: RoshaToolCall, val explanation: String) : RoshaDecision
}

enum class RoshaToolRisk { READ_ONLY, MUTATING, SENSITIVE }
data class RoshaToolSpec(val name: String, val risk: RoshaToolRisk)

interface RoshaModelAdapter {
    suspend fun decide(turn: RoshaTurn, transcript: List<String>, memory: List<String>): RoshaDecision
}
interface RoshaMemoryPort { suspend fun recall(query: String): List<String> }
interface RoshaToolPort {
    fun find(name: String): RoshaToolSpec?
    suspend fun execute(call: RoshaToolCall): String
}
interface RoshaApprovalPort {
    suspend fun consume(call: RoshaToolCall): Boolean
}

sealed interface RoshaRuntimeEvent {
    data class AssistantText(val text: String) : RoshaRuntimeEvent
    data class ToolStarted(val name: String) : RoshaRuntimeEvent
    data class ToolFinished(val name: String) : RoshaRuntimeEvent
    data class ApprovalRequired(val name: String, val explanation: String) : RoshaRuntimeEvent
}

/** Owns the agent control loop; model adapters can propose actions but cannot execute tools. */
class RoshaAgentRuntime(
    private val model: RoshaModelAdapter,
    private val memory: RoshaMemoryPort,
    private val tools: RoshaToolPort,
    private val approvals: RoshaApprovalPort,
    private val maxSteps: Int = 8
) {
    init { require(maxSteps in 1..32) }

    suspend fun run(turn: RoshaTurn, emit: suspend (RoshaRuntimeEvent) -> Unit): String {
        val transcript = mutableListOf("user: ${turn.userText}")
        val recalled = memory.recall(turn.userText).take(12)
        repeat(maxSteps) {
            when (val decision = model.decide(turn, transcript.toList(), recalled)) {
                is RoshaDecision.Answer -> {
                    transcript += "assistant: ${decision.text}"
                    emit(RoshaRuntimeEvent.AssistantText(decision.text))
                    return decision.text
                }
                is RoshaDecision.NeedApproval -> {
                    emit(RoshaRuntimeEvent.ApprovalRequired(decision.call.name, decision.explanation))
                    return "برای اجرای این عملیات، تأیید صریح لازم است."
                }
                is RoshaDecision.CallTool -> {
                    val spec = tools.find(decision.call.name) ?: return "ابزار ناشناخته است و اجرا نشد."
                    if (spec.risk != RoshaToolRisk.READ_ONLY && !approvals.consume(decision.call)) {
                        emit(RoshaRuntimeEvent.ApprovalRequired(spec.name, "این ابزار تغییردهنده یا حساس است."))
                        return "اجرای ابزار بدون تأیید معتبر مجاز نیست."
                    }
                    emit(RoshaRuntimeEvent.ToolStarted(spec.name))
                    val result = tools.execute(decision.call)
                    emit(RoshaRuntimeEvent.ToolFinished(spec.name))
                    transcript += "tool:${spec.name}: $result"
                }
            }
        }
        return "محدودیت گام‌های اجرای عامل به پایان رسید؛ عملیات متوقف شد."
    }
}
