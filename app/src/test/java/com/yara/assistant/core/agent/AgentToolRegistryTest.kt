package com.yara.assistant.core.agent

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AgentToolRegistryTest {
    private class StubTool(
        override val descriptor: ToolDescriptor,
        private val response: String
    ) : AgentTool {
        override suspend fun execute(invocation: ToolInvocation) =
            AgentToolResult(success = true, output = response)
    }

    @Test
    fun resolvesOnlyRegisteredTools() {
        val registry = AgentToolRegistry(
            listOf(StubTool(ToolDescriptor("memory.search", ToolRisk.READ_ONLY), "found"))
        )
        assertNotNull(registry.find("memory.search"))
        assertNull(registry.find("device.delete"))
    }

    @Test
    fun duplicateNamesAreRejected() {
        val first = StubTool(ToolDescriptor("memory.search", ToolRisk.READ_ONLY), "one")
        val second = StubTool(ToolDescriptor("memory.search", ToolRisk.SENSITIVE), "two")
        val error = runCatching { AgentToolRegistry(listOf(first, second)) }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
    }

    @Test
    fun descriptorsAreSortedAndReadOnlyListExcludesApprovalRequiredTools() {
        val registry = AgentToolRegistry(
            listOf(
                StubTool(ToolDescriptor("device.status", ToolRisk.READ_ONLY), "status"),
                StubTool(ToolDescriptor("memory.search", ToolRisk.READ_ONLY, true), "memory"),
                StubTool(ToolDescriptor("calendar.create", ToolRisk.LOW_IMPACT), "calendar")
            )
        )
        assertEquals(
            listOf("calendar.create", "device.status", "memory.search"),
            registry.descriptors().map { it.name }
        )
        assertEquals(listOf("device.status"), registry.readOnlyTools().map { it.name })
    }

    @Test
    fun registeredToolCanExecuteItsImplementation() = runBlocking {
        val registry = AgentToolRegistry(
            listOf(StubTool(ToolDescriptor("memory.search", ToolRisk.READ_ONLY), "match"))
        )
        val result = registry.find("memory.search")!!.execute(
            ToolInvocation("memory.search", """{"query":"rosha"}""")
        )
        assertTrue(result.success)
        assertEquals("match", result.output)
    }
    @Test
    fun registryPreservesToolDescriptionAndInputSchema() {
        val schema = """{"type":"object","required":["query"]}"""
        val descriptor = ToolDescriptor(
            name = "memory.search",
            risk = ToolRisk.READ_ONLY,
            description = "Search saved memories.",
            inputSchemaJson = schema
        )
        val registered = AgentToolRegistry(listOf(StubTool(descriptor, "found")))
        assertEquals("Search saved memories.", registered.find("memory.search")?.descriptor?.description)
        assertEquals(schema, registered.find("memory.search")?.descriptor?.inputSchemaJson)
    }

}
