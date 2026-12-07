package com.yara.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class YaraMemoryCommandParserTest {
    @Test
    fun parsesSaveCommandInPersian() {
        assertEquals(
            YaraMemoryCommand.Save("من پاسخ فارسی را ترجیح می‌دهم"),
            YaraMemoryCommandParser.parse("به خاطر بسپار: من پاسخ فارسی را ترجیح می‌دهم")
        )
    }

    @Test
    fun parsesForgetCommandInPersian() {
        assertEquals(
            YaraMemoryCommand.Forget("ترجیح قدیمی"),
            YaraMemoryCommandParser.parse("فراموش کن، ترجیح قدیمی")
        )
    }

    @Test
    fun parsesListCommand() {
        assertEquals(YaraMemoryCommand.List, YaraMemoryCommandParser.parse("فهرست حافظه"))
    }

    @Test
    fun ignoresOrdinaryConversationAndEmptyMemoryCommands() {
        assertNull(YaraMemoryCommandParser.parse("سلام یارا"))
        assertNull(YaraMemoryCommandParser.parse("به خاطر بسپار"))
        assertNull(YaraMemoryCommandParser.parse("فراموش کن:"))
    }
    @Test
    fun parsesExplicitMemorySearchCommand() {
        assertEquals(
            YaraMemoryCommand.Search("ترجیحات زبان فارسی"),
            YaraMemoryCommandParser.parse("جستجو در حافظه: ترجیحات زبان فارسی")
        )
    }

    @Test
    fun rejectsEmptyOrOversizedMemorySearchCommand() {
        assertNull(YaraMemoryCommandParser.parse("جستجو در حافظه"))
        assertNull(YaraMemoryCommandParser.parse("جستجو در حافظه: x"))
        assertNull(YaraMemoryCommandParser.parse("جستجو در حافظه: " + "الف".repeat(241)))
    }

}
