package io.github.mrionator.trophytracker

import io.github.mrionator.trophytracker.util.Format
import kotlin.test.Test
import kotlin.test.assertEquals

class FormatTest {
    @Test fun relativeTime() {
        assertEquals("just now", Format.relativeTime(1_000, nowSeconds = 1_030))
        assertEquals("5 min ago", Format.relativeTime(1_000, nowSeconds = 1_300))
        assertEquals("1 hour ago", Format.relativeTime(0, nowSeconds = 3_600))
        assertEquals("3 days ago", Format.relativeTime(0, nowSeconds = 3 * 86_400))
    }

    @Test fun compactCount() {
        assertEquals("999", Format.compactCount(999))
        assertEquals("1.2K", Format.compactCount(1_234))
        assertEquals("3M", Format.compactCount(3_000_000))
    }

    @Test fun durationAndPercent() {
        assertEquals("4:05", Format.duration(245))
        assertEquals("1:02:03", Format.duration(3_723))
        assertEquals("3.5%", Format.percent(3.46))
        assertEquals("42%", Format.percent(42.2))
    }

    @Test fun interval() {
        assertEquals("Every 15 minutes", Format.interval(15))
        assertEquals("Every hour", Format.interval(60))
        assertEquals("Every 3 hours", Format.interval(180))
    }
}
