package com.yara.assistant.core.agent

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.atomic.AtomicBoolean

class AgentToolDispatcherTest {
    private class CountingTool(
        override val descriptor: ToolDescriptor
    ) : AgentTool {
        var calls = 0
        override suspend fun execute(invocation: ToolInvocation): AgentToolResult {
            calls++
            return AgentToolResult(true, "executed")
        }
    }

    @Test
    fun sensitiveToolCannotRunWithoutApproval() = runBlocking {
        val tool = CountingTool(ToolDescriptor("device.send_message", ToolRisk.SENSITIVE))
        val dispatcher = AgentToolDispatcher(AgentToolRegistry(listOf(tool)))
        val result = dispatcher.dispatch(
            ToolInvocation("device.send_message", """{"to":"contact","text":"hello"}"""),
            nowEpochMillis = 100
        )
        assertTrue(result is AgentToolDispatchResult.ApprovalRequired)
        assertEquals(0, tool.calls)
    }

    @Test
    fun singleUseApprovalMustBeAtomicallyConsumedBeforeExecution() = runBlocking {
        val tool = CountingTool(ToolDescriptor("files.delete", ToolRisk.DESTRUCTIVE))
        var consumed = false
        val dispatcher = AgentToolDispatcher(AgentToolRegistry(listOf(tool))) {
            if (consumed) false else { consumed = true; true }
        }
        val invocation = ToolInvocation("files.delete", """{"path":"temporary.txt"}""")
        val approval = ExactToolApproval(
            invocation.toolName,
            AgentExecutionPolicy.sha256(invocation.canonicalArguments),
            expiresAtEpochMillis = 200
        )
        val first = dispatcher.dispatch(invocation, approval, nowEpochMillis = 100)
        val second = dispatcher.dispatch(invocation, approval, nowEpochMillis = 100)
        assertTrue(first is AgentToolDispatchResult.Completed)
        assertTrue(second is AgentToolDispatchResult.Blocked)
        assertEquals(1, tool.calls)
    }

    @Test
    fun unregisteredToolNeverRuns() = runBlocking {
        val tool = CountingTool(ToolDescriptor("memory.search", ToolRisk.READ_ONLY))
        val dispatcher = AgentToolDispatcher(AgentToolRegistry(listOf(tool)))
        val result = dispatcher.dispatch(
            ToolInvocation("device.wipe", "{}"),
            nowEpochMillis = 100
        )
        assertTrue(result is AgentToolDispatchResult.Blocked)
        assertEquals(0, tool.calls)
    }
    @Test
    fun concurrentDispatchesCannotReuseOneSingleUseApproval() = runBlocking {
        val tool = CountingTool(ToolDescriptor("files.delete", ToolRisk.DESTRUCTIVE))
        val consumed = AtomicBoolean(false)
        val dispatcher = AgentToolDispatcher(AgentToolRegistry(listOf(tool))) {
            consumed.compareAndSet(false, true)
        }
        val invocation = ToolInvocation("files.delete", """{"path":"race.txt"}""")
        val approval = ExactToolApproval(
            invocation.toolName,
            AgentExecutionPolicy.sha256(invocation.canonicalArguments),
            expiresAtEpochMillis = 200
        )

        val results = coroutineScope {
            listOf(
                async(Dispatchers.Default) {
                    dispatcher.dispatch(invocation, approval, nowEpochMillis = 100)
                },
                async(Dispatchers.Default) {
                    dispatcher.dispatch(invocation, approval, nowEpochMillis = 100)
                }
            ).awaitAll()
        }

        assertEquals(1, results.count { it is AgentToolDispatchResult.Completed })
        assertEquals(1, results.count { it is AgentToolDispatchResult.Blocked })
        assertEquals(1, tool.calls)
    }

    @Test
    fun toolExceptionsAreContainedAsFailedResults() = runBlocking {
        val tool = object : AgentTool {
            override val descriptor = ToolDescriptor("memory.search", ToolRisk.READ_ONLY)
            override suspend fun execute(invocation: ToolInvocation): AgentToolResult {
                error("sensitive internal detail")
            }
        }
        val dispatcher = AgentToolDispatcher(AgentToolRegistry(listOf(tool)))
        val result = dispatcher.dispatch(
            ToolInvocation("memory.search", """{"query":"test"}"""),
            nowEpochMillis = 100
        )
        assertTrue(result is AgentToolDispatchResult.Failed)
    }

    @Test
    fun coroutineCancellationIsNeverConvertedIntoToolFailure() = runBlocking {
        val tool = object : AgentTool {
            override val descriptor = ToolDescriptor("memory.search", ToolRisk.READ_ONLY)
            override suspend fun execute(invocation: ToolInvocation): AgentToolResult {
                throw CancellationException("cancelled")
            }
        }
        val dispatcher = AgentToolDispatcher(AgentToolRegistry(listOf(tool)))
        val deferred = async {
            dispatcher.dispatch(
                ToolInvocation("memory.search", """{"query":"test"}"""),
                nowEpochMillis = 100
            )
        }
        val error = runCatching { deferred.await() }.exceptionOrNull()
        assertTrue(error is CancellationException)
    }

}
