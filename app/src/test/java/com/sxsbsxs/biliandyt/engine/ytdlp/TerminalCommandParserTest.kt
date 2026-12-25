package com.sxsbsxs.biliandyt.engine.ytdlp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TerminalCommandParserTest {
    @Test
    fun extractsUrlAndFlagsRegardlessOfOrder() {
        val parsed = TerminalCommandParser.parse("-F --no-mtime https://www.bilibili.com/video/BV1xx")
        assertEquals("https://www.bilibili.com/video/BV1xx", parsed.url)
        assertEquals(listOf("-F", "--no-mtime"), parsed.options)
    }

    @Test
    fun handlesQuotedValuesAndVersionShortcut() {
        val parsed = TerminalCommandParser.parse("https://example.com/v -f 'bv*+ba/b'")
        assertEquals(listOf("-f", "bv*+ba/b"), parsed.options)
        assertTrue(TerminalCommandParser.parse("--version").versionOnly)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsMissingUrl() {
        TerminalCommandParser.parse("-F")
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsExecOption() {
        TerminalCommandParser.parse("https://example.com --exec touch")
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsOutputOverride() {
        TerminalCommandParser.parse("https://example.com -o /tmp/x")
    }
}
