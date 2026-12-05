package cz.trexify.timetracker.ui.statistics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import cz.trexify.timetracker.R
import cz.trexify.timetracker.data.TimeSummary

@Composable
internal fun StatisticsSummary(summary: TimeSummary?) {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            stringResource(R.string.statistics_total),
            style = MaterialTheme.typography.titleMedium,
        )
        Text(
            text = stringResource(R.string.statistics_summary_description),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        listOf(
                stringResource(R.string.period_today) to summary?.dayMinutes,
                stringResource(R.string.period_this_week) to summary?.weekMinutes,
                stringResource(R.string.period_this_month) to summary?.monthMinutes,
            )
            .forEach { (label, minutes) ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Text(
                        label,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text =
                            minutes?.let { formatTime(it) }
                                ?: stringResource(R.string.value_unavailable),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.End,
                    )
                }
            }
    }
}
