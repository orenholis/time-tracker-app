package cz.trexify.timetracker.ui.history

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import cz.trexify.timetracker.R
import cz.trexify.timetracker.ui.projects.ProjectsUiState
import cz.trexify.timetracker.ui.tracking.shared.ProjectPicker
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

@Composable
internal fun HistoryFilters(
    state: HistoryUiState,
    projectsState: ProjectsUiState,
    onFiltrationChange: (LocalDate?, LocalDate?, Long?) -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val today = LocalDate.now(ZoneId.of("Europe/Prague"))
    val initialTo = state.to ?: today
    var fromDay by
        rememberSaveable(state.from, state.to, state.filteredProjectId) {
            mutableStateOf((state.from ?: initialTo.withDayOfMonth(1)).toEpochDay())
        }
    var toDay by
        rememberSaveable(state.from, state.to, state.filteredProjectId) {
            mutableStateOf(initialTo.toEpochDay())
        }
    var projectId by
        rememberSaveable(state.from, state.to, state.filteredProjectId) {
            mutableStateOf(state.filteredProjectId)
        }
    val from = LocalDate.ofEpochDay(fromDay)
    val to = LocalDate.ofEpochDay(toDay)
    val invalidPeriod = to.isBefore(from)
    val project = projectsState.projects.find { it.id == projectId }
    val expandedDescription =
        stringResource(if (expanded) R.string.filters_expanded else R.string.filters_collapsed)

    Column(modifier = Modifier.padding(bottom = 16.dp)) {
        OutlinedButton(
            onClick = { expanded = !expanded },
            modifier =
                Modifier.fillMaxWidth().semantics {
                    stateDescription = expandedDescription
                },
        ) {
            Text(stringResource(R.string.filters_label), modifier = Modifier.weight(1f))
            Icon(
                imageVector =
                    if (expanded) Icons.Default.KeyboardArrowUp
                    else Icons.Default.KeyboardArrowDown,
                contentDescription = null,
            )
        }

        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier.padding(top = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                HistoryDatePicker(
                    label = stringResource(R.string.date_from),
                    date = from,
                    onDateChange = { fromDay = it.toEpochDay() },
                )
                HistoryDatePicker(
                    label = stringResource(R.string.date_to),
                    date = to,
                    onDateChange = { toDay = it.toEpochDay() },
                )
                ProjectPicker(
                    projects = projectsState.projects,
                    project = project,
                    onProjectChange = { projectId = it.id },
                    enabled = projectsState.isLoaded && !projectsState.isLoading,
                    onAllProjectsSelected = { projectId = null },
                )

                if (invalidPeriod) {
                    Text(
                        text = stringResource(R.string.date_range_invalid),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                if (projectsState.isLoading) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                }

                Button(
                    onClick = { onFiltrationChange(from, to, projectId) },
                    enabled = !invalidPeriod && !state.isLoadingEntries,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.apply_filters))
                }
                TextButton(
                    onClick = {
                        fromDay = today.withDayOfMonth(1).toEpochDay()
                        toDay = today.toEpochDay()
                        projectId = null
                        onFiltrationChange(null, null, null)
                    },
                    enabled = !state.isLoadingEntries,
                    modifier = Modifier.align(Alignment.End),
                ) {
                    Text(stringResource(R.string.reset_filters))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HistoryDatePicker(
    label: String,
    date: LocalDate,
    onDateChange: (LocalDate) -> Unit,
) {
    var showDialog by rememberSaveable { mutableStateOf(false) }

    OutlinedButton(onClick = { showDialog = true }, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.weight(1f).padding(vertical = 4.dp),
            horizontalAlignment = Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(label, style = MaterialTheme.typography.labelMedium)
            Text(
                date.format(DateTimeFormatter.ofPattern(stringResource(R.string.date_pattern))),
                style = MaterialTheme.typography.bodyLarge,
            )
        }
        Icon(Icons.Default.DateRange, contentDescription = null)
    }

    if (showDialog) {
        val pickerState =
            rememberDatePickerState(
                initialSelectedDateMillis =
                    date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
            )
        DatePickerDialog(
            onDismissRequest = { showDialog = false },
            confirmButton = {
                TextButton(
                    enabled = pickerState.selectedDateMillis != null,
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            onDateChange(
                                Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                            )
                        }
                        showDialog = false
                    },
                ) {
                    Text(stringResource(R.string.select))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        ) {
            DatePicker(
                state = pickerState,
                title = { Text(label, modifier = Modifier.padding(start = 24.dp, top = 16.dp)) },
            )
        }
    }
}
