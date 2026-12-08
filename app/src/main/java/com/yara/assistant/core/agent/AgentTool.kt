package com.yara.assistant.core.agent

/**
 * A registered capability exposed to the agent loop.
 *
 * Tools must validate their own input schema and must not infer user consent from
 * model-generated text. Authorization is checked separately by AgentExecutionPolicy.
 */
interface AgentTool {
    val descriptor: ToolDescriptor

    suspend fun execute(invocation: ToolInvocation): AgentToolResult
}

data class AgentToolResult(
    val success: Boolean,
    val output: String,
    val contentType: String = "text/plain"
)

/**
 * Immutable, run-safe registry. Duplicate names are rejected rather than silently
 * replacing an existing capability with a different implementation.
 */
class AgentToolRegistry(tools: Collection<AgentTool>) {
    private val byName: Map<String, AgentTool>

    init {
        require(tools.all { it.descriptor.name.matches(TOOL_NAME) }) {
            "Tool names must use lowercase letters, digits, dot, underscore or hyphen."
        }
        val grouped = tools.groupBy { it.descriptor.name }
        val duplicates = grouped.filterValues { it.size > 1 }.keys
        require(duplicates.isEmpty()) { "Duplicate tool names: ${duplicates.sorted().joinToString()}" }
        byName = grouped.mapValues { it.value.single() }
    }

    fun find(name: String): AgentTool? = byName[name]

    fun descriptors(): List<ToolDescriptor> =
        byName.values.map { it.descriptor }.sortedBy { it.name }

    fun readOnlyTools(): List<ToolDescriptor> =
        descriptors().filter { it.risk == ToolRisk.READ_ONLY && !it.requiresExplicitApproval }

    companion object {
        private val TOOL_NAME = Regex("[a-z][a-z0-9._-]{1,79}")
    }
}


/** Bounds tool output before it is added to a model or conversation context. */
object AgentToolOutputLimiter {
    const val DEFAULT_MAX_CHARS = 12_000
    private const val TRUNCATION_NOTICE = "\\n… ادامه خروجی برای محدودماندن حجم ابزار نمایش داده نشد."

    fun limit(value: String, maxChars: Int = DEFAULT_MAX_CHARS): String {
        require(maxChars > 0) { "Maximum output length must be positive." }
        if (value.length <= maxChars) return value
        if (maxChars <= TRUNCATION_NOTICE.length) return value.take(maxChars)
        return value.take(maxChars - TRUNCATION_NOTICE.length).trimEnd() + TRUNCATION_NOTICE
    }
}
