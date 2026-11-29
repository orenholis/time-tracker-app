package cz.trexify.timetracker.ui.statistics

import cz.trexify.timetracker.data.TimeEntry
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class StatisticsChartTest {
    @Test
    fun sumsCompletedEntriesAndIncludesEmptyDaysWithinInclusivePeriod() {
        val today = LocalDate.of(2026, 11, 29)
        val result = dailyWorkTime(
            listOf(
                entry("2026-11-23T10:00:00", 10),
                entry("2026-11-29T09:00:00", 65),
                entry("2026-11-29T11:00:00", 25),
                entry("2026-11-22T10:00:00", 300),
                entry("2026-11-30T10:00:00", 300),
                entry("2026-11-29T12:00:00", 300, running = true),
            ),
            FiltrationTimePeriod.LAST_7_DAYS,
            today,
        )

        assertEquals(7, result.size)
        assertEquals(DailyWorkTime(today.minusDays(6), 10), result.first())
        assertEquals(DailyWorkTime(today, 90), result.last())
        assertEquals(listOf(0L, 0L, 0L, 0L, 0L), result.subList(1, 6).map { it.minutes })
    }

    @Test
    fun groupsOffsetTimestampsByPragueDateAcrossMonthBoundary() {
        val entries = listOf(
            entry("2026-11-30T23:30:00Z", 45),
            entry("2026-12-01T00:30:00+01:00", 15),
            entry("2026-11-30T12:00:00", 30),
        )
        val today = LocalDate.of(2026, 12, 1)

        assertEquals(listOf(DailyWorkTime(today, 60)), dailyWorkTime(entries, FiltrationTimePeriod.TODAY, today))
        assertEquals(
            listOf(DailyWorkTime(today.minusDays(1), 30)),
            dailyWorkTime(entries, FiltrationTimePeriod.YESTERDAY, today),
        )
    }

    @Test
    fun emptyNinetyDayPeriodContainsEveryDayAcrossYearBoundary() {
        val today = LocalDate.of(2027, 1, 15)
        val result = dailyWorkTime(emptyList(), FiltrationTimePeriod.LAST_90_DAYS, today)

        assertEquals(90, result.size)
        assertEquals(today.minusDays(89), result.first().date)
        assertEquals(today, result.last().date)
        assertEquals(0L, result.sumOf { it.minutes })
        assertEquals(90, result.map { it.date }.distinct().size)
    }

    private fun entry(start: String, minutes: Long, running: Boolean = false) =
        TimeEntry(1, 1, "Projekt", "Práce", null, start, minutes, running)
}
