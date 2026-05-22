package org.andhole.android.feature.rules

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BulkRulesParserTest {

    @Test
    fun parse_acceptsOneDomainPerLine() {
        val r = BulkRulesParser.parse("ads.example.com\ntracker.example.com\n")
        assertEquals(listOf("ads.example.com", "tracker.example.com"), r.accepted)
        assertTrue(r.rejected.isEmpty())
    }

    @Test
    fun parse_lowercases_dedups_andSplitsOnWhitespaceWithinALine() {
        val r = BulkRulesParser.parse("A.com B.com\nA.COM\nb.com\n")
        assertEquals(listOf("a.com", "b.com"), r.accepted)
    }

    @Test
    fun parse_stripsHashComments_andEmptyLines() {
        val r = BulkRulesParser.parse(
            """
            # This is a Pi-hole export
            ads.example.com  # tail comment

            tracker.example.com
            #commented.example.com
            """.trimIndent(),
        )
        assertEquals(listOf("ads.example.com", "tracker.example.com"), r.accepted)
    }

    @Test
    fun parse_rejectsSingleLabel_andIllegalChars() {
        val r = BulkRulesParser.parse("localhost\nfoo bar baz\nads<>.example.com\n")
        assertEquals(listOf("foo", "bar", "baz", "ads<>.example.com").size, 4)
        val rejected = r.rejected.map { it.raw to it.reason }
        assertTrue(rejected.contains("localhost" to "no dot (single-label domain)"))
        assertTrue(rejected.contains("foo" to "no dot (single-label domain)"))
        assertTrue(rejected.contains("ads<>.example.com" to "illegal character"))
        assertEquals(listOf<String>(), r.accepted)
    }

    @Test
    fun parse_reportsLineNumbers_inRejections() {
        val r = BulkRulesParser.parse("ok.example.com\nbad\nok2.example.com\n")
        assertEquals(listOf("ok.example.com", "ok2.example.com"), r.accepted)
        assertEquals(2, r.rejected.single().lineNumber)
    }
}
