package cz.trexify.timetracker.ui.statistics

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.animateScrollBy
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cz.trexify.timetracker.R
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.launch

@Composable
internal fun StatisticsChart(statistics: StatisticsData, period: FiltrationTimePeriod) {
    val days = statistics.days
    if (days.isEmpty()) return
    val initialDay = days.lastOrNull { it.minutes > 0 } ?: days.last()
    var selectedDay by rememberSaveable(period, days) {
        mutableStateOf(initialDay.date.toEpochDay())
    }
    val selected = days.find { it.date.toEpochDay() == selectedDay } ?: days.last()
    val maxMinutes = statistics.chartMaxMinutes
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    val dayWidth = with(LocalDensity.current) { 48.dp.toPx() }
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val barColor = MaterialTheme.colorScheme.primary
    val inactiveBarColor = barColor.copy(alpha = 0.55f)
    val datePattern = stringResource(R.string.date_pattern)
    val shortDatePattern = stringResource(R.string.short_date_pattern)
    val dateFormat = remember(datePattern) { DateTimeFormatter.ofPattern(datePattern) }
    val shortDateFormat =
        remember(shortDatePattern) { DateTimeFormatter.ofPattern(shortDatePattern) }

    LaunchedEffect(period, days, scroll.maxValue, dayWidth) {
        val index = days.indexOf(initialDay)
        val viewportWidth = days.size * dayWidth - scroll.maxValue
        val position = ((index + 0.5f) * dayWidth - viewportWidth / 2).toInt()
        scroll.scrollTo(position.coerceIn(0, scroll.maxValue))
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.statistics_chart_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                enabled = scroll.canScrollBackward,
                onClick = { scope.launch { scroll.animateScrollBy(-7 * dayWidth) } },
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    stringResource(R.string.statistics_chart_previous),
                )
            }
            IconButton(
                enabled = scroll.canScrollForward,
                onClick = { scope.launch { scroll.animateScrollBy(7 * dayWidth) } },
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    stringResource(R.string.statistics_chart_next),
                )
            }
        }
        Text(
            text =
                stringResource(
                    R.string.date_and_duration,
                    selected.date.format(dateFormat),
                    formatTime(selected.minutes),
                ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.height(160.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                listOf(maxMinutes, maxMinutes / 2, 0.0).forEach { minutes ->
                    val hours = minutes / 60
                    Text(
                        text =
                            if (hours % 1 == 0.0) {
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
                        drawLine(
                            gridColor,
                            Offset(0f, y),
                            Offset(size.width, y),
                            strokeWidth = 1.dp.toPx(),
                        )
                    }
                }

                Row(modifier = Modifier.horizontalScroll(scroll)) {
                    days.forEach { day ->
                        val isSelected = day.date == selected.date
                        val dayDescription =
                            stringResource(
                                R.string.statistics_day_description,
                                day.date.format(dateFormat),
                                formatTime(day.minutes),
                            )
                        Column(
                            modifier =
                                Modifier.width(48.dp)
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
                                modifier =
                                    Modifier.fillMaxWidth()
                                        .height(160.dp)
                                        .padding(horizontal = 8.dp),
                                contentAlignment = Alignment.BottomCenter,
                            ) {
                                if (day.minutes > 0) {
                                    Box(
                                        modifier =
                                            Modifier.fillMaxWidth()
                                                .fillMaxHeight(
                                                    (day.minutes / maxMinutes)
                                                        .toFloat()
                                                        .coerceIn(0f, 1f)
                                                )
                                                .clip(
                                                    RoundedCornerShape(
                                                        topStart = 4.dp,
                                                        topEnd = 4.dp,
                                                    )
                                                )
                                                .background(
                                                    if (isSelected) barColor else inactiveBarColor
                                                )
                                    )
                                }
                            }
                            Text(
                                text = day.date.format(shortDateFormat),
                                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight =
                                    if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            )
                        }
                    }
                }
            }
        }

        Text(
            text =
                stringResource(
                    R.string.statistics_chart_hint,
                    days.first().date.format(dateFormat),
                    days.last().date.format(dateFormat),
                ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
