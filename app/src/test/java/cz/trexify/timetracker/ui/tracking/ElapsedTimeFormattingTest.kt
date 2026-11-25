package cz.trexify.timetracker.ui.tracking

import org.junit.Assert.assertEquals
import org.junit.Test

class ElapsedTimeFormattingTest {
    @Test
    fun millisecondsAreDisplayedAsWholeSeconds() {
        assertEquals("00:00:00", formatElapsedTime(0L))
        assertEquals("00:00:00", formatElapsedTime(999L))
        assertEquals("00:00:01", formatElapsedTime(1000L))
    }

    @Test
    fun secondsAndMinutesRollOverCorrectly() {
        assertEquals("00:00:59", formatElapsedTime(59_999L))
        assertEquals("00:01:00", formatElapsedTime(60_000L))
        assertEquals("00:59:59", formatElapsedTime(3_599_999L))
        assertEquals("01:00:00", formatElapsedTime(3_600_000L))
    }

    @Test
    fun durationDoesNotWrapAtMidnight() {
        assertEquals("25:01:01", formatElapsedTime(90_061_000L))
    }

    @Test
    fun serverStartDeterminesElapsedTimeAfterReopening() {
        val entry = cz.trexify.timetracker.data.TimeEntry(
            1, 1, "Web", "Práce", null, "2026-11-25T10:00:00", 0, true
        )

        assertEquals(3_600_000L, timerElapsedMillis(entry, java.time.Instant.parse("2026-11-25T10:00:00Z")))
        assertEquals(0L, timerElapsedMillis(entry, java.time.Instant.parse("2026-11-25T08:59:00Z")))
    }

}
