package cz.trexify.timetracker.ui.tracking

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ManualDurationTest {
    @Test
    fun convertsHoursAndMinutesToMilliseconds() {
        assertEquals(5_400_000L, manualDurationMillis("1", "30"))
        assertEquals(60_000L, manualDurationMillis("", "1"))
        assertEquals(3_600_000L, manualDurationMillis("1", ""))
        assertEquals(3_599_940_000L, manualDurationMillis("999", "59"))
    }

    @Test
    fun rejectsZeroNegativeAndOutOfRangeDuration() {
        assertNull(manualDurationMillis("", ""))
        assertNull(manualDurationMillis("0", "0"))
        assertNull(manualDurationMillis("-1", "30"))
        assertNull(manualDurationMillis("0", "60"))
        assertNull(manualDurationMillis("1000", "0"))
    }

    @Test
    fun rejectsInvalidNumbersWithoutOverflow() {
        assertNull(manualDurationMillis("text", "10"))
        assertNull(manualDurationMillis("1", "1.5"))
        assertNull(manualDurationMillis("9999999999999999", "0"))
    }
}
