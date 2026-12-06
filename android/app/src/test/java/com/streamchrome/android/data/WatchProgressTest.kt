package com.streamchrome.android.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WatchProgressTest {

    @Test
    fun shouldResume_requiresOver15sAndUnder95Percent() {
        val duration = 100_000L
        assertFalse(Parsers.shouldResume(0L, duration))
        assertFalse(Parsers.shouldResume(15_000L, duration))
        assertTrue(Parsers.shouldResume(15_001L, duration))
        assertTrue(Parsers.shouldResume(50_000L, duration))
        assertFalse(Parsers.shouldResume(95_000L, duration))
        assertFalse(Parsers.shouldResume(20_000L, 0L))
    }
}
