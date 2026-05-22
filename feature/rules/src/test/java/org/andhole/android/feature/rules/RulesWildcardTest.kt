package org.andhole.android.feature.rules

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.regex.Pattern

class RulesWildcardTest {

    @Test
    fun wildcardWrap_escapesDots_andLowercases() {
        assertEquals("(?:.*\\.|^)example\\.com\\.$", wildcardWrap("Example.com"))
    }

    @Test
    fun wildcardWrap_trimsAndStripsTrailingDot() {
        assertEquals("(?:.*\\.|^)example\\.com\\.$", wildcardWrap("  example.com.  "))
    }

    @Test
    fun wildcardWrap_matchesApexAndSubdomain() {
        val pattern = Pattern.compile(wildcardWrap("doubleclick.net"))
        assertTrue(pattern.matcher("doubleclick.net.").matches())
        assertTrue(pattern.matcher("ad.doubleclick.net.").matches())
        assertTrue(pattern.matcher("a.b.c.doubleclick.net.").matches())
    }

    @Test
    fun wildcardWrap_doesNotMatchSiblings() {
        val pattern = Pattern.compile(wildcardWrap("doubleclick.net"))
        assertFalse(pattern.matcher("notdoubleclick.net.").matches())
        assertFalse(pattern.matcher("doubleclick.network.").matches())
        assertFalse(pattern.matcher("example.com.").matches())
    }
}
