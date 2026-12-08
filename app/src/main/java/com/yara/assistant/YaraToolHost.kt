package com.yara.assistant

import android.content.Context
import com.yara.assistant.core.agent.AgentTool
import com.yara.assistant.core.agent.AgentToolDispatcher
import com.yara.assistant.core.agent.AgentToolDispatchResult
import com.yara.assistant.core.agent.AgentToolRegistry
import com.yara.assistant.core.agent.AgentToolResult
import com.yara.assistant.core.agent.ToolDescriptor
import com.yara.assistant.core.agent.ToolInvocation
import com.yara.assistant.core.agent.ToolRisk
import org.json.JSONObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Bridges existing, read-only YARA capabilities into the ROSHA tool dispatcher.
 * No model-provided approval or write-capable tool is accepted by this host.
 */
class YaraToolHost(context: Context) {
    private val appContext = context.applicationContext

    private val registry = AgentToolRegistry(
        listOf(
            object : AgentTool {
                override val descriptor = ToolDescriptor("memory.list", ToolRisk.READ_ONLY, description = "List saved long-term memories. Read-only; does not modify memory.")

                override suspend fun execute(invocation: ToolInvocation): AgentToolResult {
                    requireEmptyArguments(invocation)
                    val memories = YaraMemoryStore(appContext).list(limit = 50)
                    val output = if (memories.isEmpty()) {
                        "هنوز موردی در حافظه بلندمدت ثبت نشده است."
                    } else {
                        memories.joinToString("\n") { "${it.id}. [${it.project}] ${it.content}" }
                    }
                    return AgentToolResult(true, boundedOutput(output))
                }
            },
            object : AgentTool {
                override val descriptor = ToolDescriptor(
                    "memory.search",
                    ToolRisk.READ_ONLY,
                    description = "Search saved long-term memories using a short text query. Read-only.",
                    inputSchemaJson = """{"type":"object","additionalProperties":false,"required":["query"],"properties":{"query":{"type":"string","minLength":2,"maxLength":240}}}"""
                )

                override suspend fun execute(invocation: ToolInvocation): AgentToolResult {
                    val args = parseArguments(invocation, setOf("query"))
                    val query = args.getString("query").trim()
                    require(query.length in 2..240) { "عبارت جستجوی حافظه باید بین ۲ تا ۲۴۰ نویسه باشد." }
                    val matches = YaraMemoryStore(appContext).relevant(query, limit = 8)
                    val output = if (matches.isEmpty()) {
                        "مورد مرتبطی در حافظه پیدا نشد."
                    } else {
                        matches.joinToString("\n")
                    }
                    return AgentToolResult(true, boundedOutput(output))
                }
            },
            object : AgentTool {
                override val descriptor = ToolDescriptor("reminders.list", ToolRisk.READ_ONLY, description = "List active reminders and due times. Read-only.")

                override suspend fun execute(invocation: ToolInvocation): AgentToolResult {
                    requireEmptyArguments(invocation)
                    val reminders = YaraReminderStore(appContext).list()
                    val formatter = SimpleDateFormat("yyyy/MM/dd HH:mm", Locale("fa"))
                    val output = if (reminders.isEmpty()) {
                        "یادآوری فعالی ثبت نشده است."
                    } else {
                        reminders.joinToString("\n") {
                            "${it.id}: ${it.title} — ${formatter.format(Date(it.dueAt))}"
                        }
                    }
                    return AgentToolResult(true, boundedOutput(output))
                }
            },
            object : AgentTool {
                override val descriptor = ToolDescriptor(
                    "tasks.list",
                    ToolRisk.READ_ONLY,
                    description = "List pending or completed tasks. Read-only.",
                    inputSchemaJson = """{"type":"object","additionalProperties":false,"required":["completed"],"properties":{"completed":{"type":"boolean"}}}"""
                )

                override suspend fun execute(invocation: ToolInvocation): AgentToolResult {
                    val args = parseArguments(invocation, setOf("completed"))
                    val completed = args.getBoolean("completed")
                    val tasks = YaraTaskStore(appContext).list(completed = completed)
                    val output = if (tasks.isEmpty()) {
                        if (completed) "هنوز کاری تکمیل‌شده ثبت نشده است."
                        else "کار باز و ناتمامی ثبت نشده است."
                    } else {
                        tasks.joinToString("\n") { "${it.id}. ${it.title}" }
                    }
                    return AgentToolResult(true, boundedOutput(output))
                }
            }
        )
    )

    private val dispatcher = AgentToolDispatcher(registry)

    fun descriptors(): List<ToolDescriptor> = registry.descriptors()

    suspend fun runReadOnly(toolName: String, arguments: JSONObject = JSONObject()): String =
        withContext(Dispatchers.IO) {
            val tool = registry.find(toolName)
                ?: return@withContext "ابزار در فهرست مجاز روشا ثبت نشده است."
            if (tool.descriptor.risk != ToolRisk.READ_ONLY || tool.descriptor.requiresExplicitApproval) {
                return@withContext "این مسیر فقط برای ابزارهای فقط‌خواندنی مجاز است."
            }

            val invocation = ToolInvocation(toolName, arguments.toString())
            when (
                val result = dispatcher.dispatch(
                    invocation = invocation,
                    nowEpochMillis = System.currentTimeMillis()
                )
            ) {
                is AgentToolDispatchResult.Completed ->
                    if (result.result.success) result.result.output else "اجرای ابزار ناموفق بود."
                is AgentToolDispatchResult.ApprovalRequired ->
                    "این عملیات به تأیید صریح نیاز دارد: ${result.reason}"
                is AgentToolDispatchResult.Blocked ->
                    "اجرای ابزار مسدود شد: ${result.reason}"
                AgentToolDispatchResult.Failed ->
                    "اجرای ابزار ناموفق بود؛ داده‌ها تغییر داده نشدند."
            }
        }

    private fun boundedOutput(value: String, limit: Int = MAX_TOOL_OUTPUT_CHARS): String =
        if (value.length <= limit) value
        else value.take(limit).trimEnd() + "\n… ادامه خروجی برای محدودماندن حجم ابزار نمایش داده نشد."

    private fun requireEmptyArguments(invocation: ToolInvocation) {
        val args = JSONObject(invocation.canonicalArguments)
        require(args.length() == 0) { "این ابزار آرگومان نمی‌پذیرد." }
    }

    private companion object {
        const val MAX_TOOL_OUTPUT_CHARS = 12_000
    }

    private fun parseArguments(invocation: ToolInvocation, expectedKeys: Set<String>): JSONObject {
        val args = JSONObject(invocation.canonicalArguments)
        val actualKeys = args.keys().asSequence().toSet()
        require(actualKeys == expectedKeys) { "ساختار آرگومان‌های ابزار معتبر نیست." }
        return args
    }
}
