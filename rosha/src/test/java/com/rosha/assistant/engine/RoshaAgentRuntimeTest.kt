package com.rosha.assistant.engine

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RoshaAgentRuntimeTest {
    @Test fun unknownToolFailsClosed() = runBlocking {
        val runtime = RoshaAgentRuntime(
            model = object : RoshaModelAdapter {
                override suspend fun decide(turn: RoshaTurn, transcript: List<String>, memory: List<String>) =
                    RoshaDecision.CallTool(RoshaToolCall("1", "missing", "{}"))
            },
            memory = object : RoshaMemoryPort {
                override suspend fun recall(query: String) = emptyList<String>()
            },
            tools = object : RoshaToolPort {
                override fun find(name: String): RoshaToolSpec? = null
                override suspend fun execute(call: RoshaToolCall) = error("must not execute")
            },
            approvals = object : RoshaApprovalPort {
                override suspend fun consume(call: RoshaToolCall) = false
            }
        )
        assertEquals("ابزار ناشناخته است و اجرا نشد.", runtime.run(RoshaTurn("t1", "test")) {})
    }

    @Test fun mutatingToolRequiresApproval() = runBlocking {
        var executed = false
        val call = RoshaToolCall("2", "task.create", """{"title":"x"}""")
        val runtime = RoshaAgentRuntime(
            model = object : RoshaModelAdapter {
                override suspend fun decide(turn: RoshaTurn, transcript: List<String>, memory: List<String>) =
                    RoshaDecision.CallTool(call)
            },
            memory = object : RoshaMemoryPort {
                override suspend fun recall(query: String) = emptyList<String>()
            },
            tools = object : RoshaToolPort {
                override fun find(name: String) = RoshaToolSpec(name, RoshaToolRisk.MUTATING)
                override suspend fun execute(call: RoshaToolCall): String {
                    executed = true
                    return "ok"
                }
            },
            approvals = object : RoshaApprovalPort {
                override suspend fun consume(call: RoshaToolCall) = false
            }
        )
        val result = runtime.run(RoshaTurn("t2", "create")) {}
        assertTrue(!executed)
        assertTrue(result.contains("تأیید"))
    }
}
