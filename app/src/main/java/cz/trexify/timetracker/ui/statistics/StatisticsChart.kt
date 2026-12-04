package cz.trexify.timetracker.ui.statistics

import androidx.compose.ui.res.stringResource
import cz.trexify.timetracker.R
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cz.trexify.timetracker.data.TimeEntry
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.ceil

internal data class DailyWorkTime(val date: LocalDate, val minutes: Long)

internal fun dailyWorkTime(
    entries: List<TimeEntry>,
    period: FiltrationTimePeriod,
    today: LocalDate,
): List<DailyWorkTime> {
    val range = period.dateRange(today)
    val byDate = entries.filterNot { it.isRunning }.mapNotNull { entry ->
        entryDate(entry.startedAt)?.takeIf { it in range }?.let { it to entry.durationMinutes }
    }.groupBy({ it.first }, { it.second }).mapValues { (_, minutes) -> minutes.sum() }

    return List(ChronoUnit.DAYS.between(range.start, range.endInclusive).toInt() + 1) { offset ->
        val date = range.start.plusDays(offset.toLong())
        DailyWorkTime(date, byDate[date] ?: 0L)
    }
}

private fun entryDate(value: String): LocalDate? = runCatching {
    OffsetDateTime.parse(value).atZoneSameInstant(ZoneId.of("Europe/Prague")).toLocalDate()
}.getOrElse {
    runCatching { LocalDate.parse(value.take(10)) }.getOrNull()
}

@Composable
internal fun StatisticsChart(entries: List<TimeEntry>, period: FiltrationTimePeriod) {
    val today = LocalDate.now(ZoneId.of("Europe/Prague"))
    val days = remember(entries, period, today) { dailyWorkTime(entries, period, today) }
    var selectedDay by rememberSaveable(period) { mutableStateOf(days.last().date.toEpochDay()) }
    val selected = days.find { it.date.toEpochDay() == selectedDay } ?: days.last()
    val maxMinutes = (ceil(days.maxOf { it.minutes } / 60.0) * 60).coerceAtLeast(60.0)
    val scroll = rememberScrollState()
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val barColor = MaterialTheme.colorScheme.primary
    val inactiveBarColor = barColor.copy(alpha = 0.55f)
    val datePattern = stringResource(R.string.date_pattern)
    val shortDatePattern = stringResource(R.string.short_date_pattern)
    val dateFormat = remember(datePattern) { DateTimeFormatter.ofPattern(datePattern) }
    val shortDateFormat = remember(shortDatePattern) { DateTimeFormatter.ofPattern(shortDatePattern) }

    LaunchedEffect(period, scroll.maxValue) { scroll.scrollTo(scroll.maxValue) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.statistics_chart_title), style = MaterialTheme.typography.titleMedium)
        Text(
            text = stringResource(R.string.date_and_duration, selected.date.format(dateFormat), formatTime(selected.minutes)),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.height(160.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                listOf(maxMinutes, maxMinutes / 2, 0.0).forEach { minutes ->
                    val hours = minutes / 60
                    Text(
                        text = if (hours % 1 == 0.0) {
                            stringResource(R.string.duration_hours, hours.toLong())
                        } else {
                            stringResource(R.string.duration_hours_decimal, hours)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Box(modifier = Modifier.weight(1f)) {
                Canvas(modifier = Modifier.fillMaxWidth().height(160.dp)) {
                    listOf(0f, size.height / 2, size.height).forEach { y ->
                        drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
                    }
                }

                Row(modifier = Modifier.horizontalScroll(scroll)) {
                    days.forEach { day ->
                        val isSelected = day.date == selected.date
                        val dayDescription = stringResource(
                            R.string.statistics_day_description,
                            day.date.format(dateFormat),
                            formatTime(day.minutes),
                        )
                        Column(
                            modifier = Modifier.width(48.dp)
                                .selectable(
                                    selected = isSelected,
                                    role = Role.Button,
                                    onClick = { selectedDay = day.date.toEpochDay() },
                                )
                                .semantics {
                                    contentDescription = dayDescription
                                },
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                modifier = Modifier.fillMaxWidth().height(160.dp).padding(horizontal = 8.dp),
                                contentAlignment = Alignment.BottomCenter,
                            ) {
                                if (day.minutes > 0) {
                                    Box(
                                        modifier = Modifier.fillMaxWidth()
                                            .fillMaxHeight((day.minutes / maxMinutes).toFloat().coerceIn(0f, 1f))
                                            .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                            .background(if (isSelected) barColor else inactiveBarColor),
                                    )
                                }
                            }
                            Text(
                                text = day.date.format(shortDateFormat),
                                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            )
                        }
                    }
                }
            }
        }

        Text(
            text = stringResource(
                R.string.statistics_chart_hint,
                days.first().date.format(dateFormat),
                days.last().date.format(dateFormat),
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
