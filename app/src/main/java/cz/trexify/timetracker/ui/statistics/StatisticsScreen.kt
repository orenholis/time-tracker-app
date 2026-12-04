package cz.trexify.timetracker.ui.statistics

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.res.stringResource
import cz.trexify.timetracker.R
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import cz.trexify.timetracker.AppContainer
import cz.trexify.timetracker.data.Project
import cz.trexify.timetracker.ui.MainScreenPreviewContent
import cz.trexify.timetracker.ui.components.AppScreen
import cz.trexify.timetracker.ui.projects.ProjectsUiState
import cz.trexify.timetracker.ui.projects.ProjectsViewModel
import cz.trexify.timetracker.ui.tracking.shared.ProjectPicker

@Composable
internal fun StatisticsRoute(container: AppContainer, userId: Long, projectsViewModel: ProjectsViewModel) {
    val factory = remember(container) {
        viewModelFactory { initializer { StatisticsViewModel(container.statisticsRepository) } }
    }
    val model: StatisticsViewModel = viewModel(key = "statistics:$userId", factory = factory)
    val activity = LocalActivity.current
    val state by model.state.collectAsStateWithLifecycle()
    val projectsState by projectsViewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(model) {
        model.loadIfNeeded()
    }

    DisposableEffect(model, activity) {
        onDispose {
            if (activity?.isChangingConfigurations != true) model.invalidate()
        }
    }

    StatisticsScreen(
        state = state,
        projectsState = projectsState,
        onFiltrationChange = model::setFiltration,
        onRetry = {
            if (projectsState.error != null) projectsViewModel.loadProjects(force = true)
            if (state.entriesError != null) model.loadEntries()
            if (state.summaryError != null) model.loadSummary()
        },
    )
}

@Composable
fun formatTime(minutes: Long): String =
    stringResource(R.string.duration_hours_minutes, minutes / 60, minutes % 60)

data class ProjectStatistics(
    val projectName: String,
    val entriesCount: Int,
    val minutesSum: Long,
)

@Composable
fun StatisticsScreen(
    state: StatisticsUiState = StatisticsUiState(),
    projectsState: ProjectsUiState = ProjectsUiState(),
    onFiltrationChange: (FiltrationTimePeriod, Long?) -> Unit = { _, _ -> },
    onRetry: () -> Unit = {},
) {
    val projects = projectsState.projects
    val project = projects.find { it.id == state.filteredProjectId }
    val onProjectChange: (Project?) -> Unit = { selectedProject ->
        onFiltrationChange(state.filteredTimePeriod, selectedProject?.id)
    }
    val onPeriodChange: (FiltrationTimePeriod) -> Unit = { period ->
        onFiltrationChange(period, state.filteredProjectId)
    }

    val noProject = stringResource(R.string.no_project)
    val statistics = remember(state.timeEntries, noProject) {
        state.timeEntries
            .filterNot { it.isRunning }
            .fold(mutableMapOf<Long?, ProjectStatistics>()) { accumulator, entry ->
                val previous = accumulator[entry.projectId]

                accumulator[entry.projectId] = ProjectStatistics(
                    projectName = entry.projectName ?: noProject,
                    entriesCount = (previous?.entriesCount ?: 0) + 1,
                    minutesSum = (previous?.minutesSum ?: 0L) + entry.durationMinutes,
                )

                accumulator
            }
    }

    val isLoading = state.isLoadingEntries || projectsState.isLoading || state.isLoadingSummary
    val errors = listOfNotNull(projectsState.error, state.entriesError, state.summaryError).distinct()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        StatisticsSummary(summary = state.summary)

        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            ProjectPicker(
                projects = projects,
                project = project,
                onProjectChange = onProjectChange,
                enabled = projectsState.isLoaded && !projectsState.isLoading,
                onAllProjectsSelected = { onProjectChange(null) },
            )
            TimePeriodPicker(
                period = state.filteredTimePeriod,
                onPeriodChange = onPeriodChange,
            )
        }

        if (isLoading) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        if (errors.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                errors.forEach { message ->
                    Text(message.asString(), color = MaterialTheme.colorScheme.error)
                }
                TextButton(onClick = onRetry, enabled = !isLoading) {
                    Text(stringResource(R.string.retry))
                }
            }
        }

        if (!state.isLoadingEntries && state.entriesError == null && !state.requiresRefresh) {
            if (statistics.isEmpty()) {
                Text(
                    text = stringResource(R.string.statistics_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                StatisticsChart(entries = state.timeEntries, period = state.filteredTimePeriod)

                Column(modifier = Modifier.fillMaxWidth()) {
                    StatisticsTableRow(
                        projectName = stringResource(R.string.project_label),
                        entries = stringResource(R.string.statistics_entries_column),
                        time = stringResource(R.string.statistics_time_column),
                        textStyle = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    HorizontalDivider()

                    statistics.values.sortedBy { it.projectName.lowercase() }.forEach { row ->
                        StatisticsTableRow(
                            projectName = row.projectName,
                            entries = row.entriesCount.toString(),
                            time = formatTime(row.minutesSum),
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun StatisticsTableRow(
    projectName: String,
    entries: String,
    time: String,
    textStyle: TextStyle = MaterialTheme.typography.bodyMedium,
    fontWeight: FontWeight = FontWeight.Normal,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = projectName,
            modifier = Modifier.weight(2f),
            style = textStyle,
            fontWeight = fontWeight,
        )
        Text(
            text = entries,
            modifier = Modifier.weight(1f),
            textAlign = TextAlign.End,
            style = textStyle,
            fontWeight = fontWeight,
        )
        Text(
            text = time,
            modifier = Modifier.weight(1.5f),
            textAlign = TextAlign.End,
            style = textStyle,
            fontWeight = fontWeight,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TimePeriodPicker(
    period: FiltrationTimePeriod,
    onPeriodChange: (FiltrationTimePeriod) -> Unit,
    enabled: Boolean = true,
) {
    var expanded by remember { mutableStateOf(false) }

    val labels = mapOf(
        FiltrationTimePeriod.TODAY to stringResource(R.string.period_today),
        FiltrationTimePeriod.YESTERDAY to stringResource(R.string.period_yesterday),
        FiltrationTimePeriod.LAST_7_DAYS to stringResource(R.string.period_last_7_days),
        FiltrationTimePeriod.LAST_30_DAYS to stringResource(R.string.period_last_30_days),
        FiltrationTimePeriod.LAST_90_DAYS to stringResource(R.string.period_last_90_days),
    )

    ExposedDropdownMenuBox(
        expanded = expanded && enabled,
        onExpandedChange = { if (enabled) expanded = it },
        modifier = Modifier.fillMaxWidth(),
    ) {
        OutlinedTextField(
            value = labels.getValue(period),
            onValueChange = {},
            readOnly = true,
            enabled = enabled,
            singleLine = true,
            label = { Text(stringResource(R.string.period_label)) },
            trailingIcon = {
                ExposedDropdownMenuDefaults.TrailingIcon(
                    expanded = expanded && enabled,
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(
                    MenuAnchorType.PrimaryNotEditable,
                    enabled = enabled,
                ),
        )

        ExposedDropdownMenu(
            expanded = expanded && enabled,
            onDismissRequest = { expanded = false },
            modifier = Modifier.heightIn(max = 320.dp),
        ) {
            FiltrationTimePeriod.entries.forEach { item ->
                val isSelected = item == period

                DropdownMenuItem(
                    text = {
                        Text(
                            text = labels.getValue(item),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            fontWeight = if (isSelected) {
                                FontWeight.SemiBold
                            } else {
                                FontWeight.Normal
                            },
                        )
                    },
                    trailingIcon = {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    },
                    modifier = Modifier.semantics {
                        selected = isSelected
                    },
                    onClick = {
                        onPeriodChange(item)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Preview(name = "Statistiky s hlavičkou a navigací", showBackground = true, showSystemUi = true, widthDp = 390, heightDp = 844, apiLevel = 35)
@Preview(name = "Statistiky na menším displeji", showBackground = true, widthDp = 320, heightDp = 640, fontScale = 1.3f, apiLevel = 35)
@Composable
private fun StatisticsPreview() {
    MainScreenPreviewContent(AppScreen.Statistics)
}
