package cz.trexify.timetracker.ui.history

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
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
import cz.trexify.timetracker.R
import cz.trexify.timetracker.data.TimeEntry
import cz.trexify.timetracker.ui.MainScreenPreviewContent
import cz.trexify.timetracker.ui.components.AppScreen
import cz.trexify.timetracker.ui.projects.ProjectsUiState
import cz.trexify.timetracker.ui.projects.ProjectsViewModel
import cz.trexify.timetracker.ui.statistics.formatTime
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
internal fun HistoryRoute(
    container: AppContainer,
    userId: Long,
    projectsViewModel: ProjectsViewModel,
) {
    val factory =
        remember(container) {
            viewModelFactory { initializer { HistoryViewModel(container.historyRepository) } }
        }
    val model: HistoryViewModel = viewModel(key = "history:$userId", factory = factory)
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

    HistoryScreen(
        state = state,
        projectsState = projectsState,
        onFiltrationChange = model::setFiltration,
        onLoadMore = model::loadNextPage,
        onRetry = {
            if (state.timeEntries == null) model.loadEntries() else model.loadNextPage()
        },
        onRetryProjects = { projectsViewModel.loadProjects(force = true) },
    )
}

@Composable
fun HistoryScreen(
    state: HistoryUiState = HistoryUiState(),
    projectsState: ProjectsUiState = ProjectsUiState(),
    onFiltrationChange: (LocalDate?, LocalDate?, Long?) -> Unit = { _, _, _ -> },
    onLoadMore: () -> Unit = {},
    onRetry: () -> Unit = {},
    onRetryProjects: () -> Unit = {},
) {
    val listState = rememberLazyListState()
    val entries = state.timeEntries?.items.orEmpty()
    val errors = listOfNotNull(projectsState.error, state.entriesError).distinct()

    LaunchedEffect(state.from, state.to, state.filteredProjectId) {
        listState.scrollToItem(0)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (errors.isNotEmpty()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp)
            ) {
                HistoryError(
                    message = errors.map { it.asString() }.joinToString("\n"),
                    onRetry = {
                        if (projectsState.error != null) onRetryProjects()
                        if (state.entriesError != null) onRetry()
                    },
                    isLoading = projectsState.isLoading || state.isLoadingEntries,
                )
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            state = listState,
            contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 24.dp),
        ) {
            item(key = "filters") {
                HistoryFilters(state, projectsState, onFiltrationChange)
            }

            items(entries, key = { it.id }) { entry ->
                HistoryEntryRow(entry)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }

            item(key = "listStatus") {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    when {
                        state.timeEntries?.hasNext == true && state.entriesError == null -> {
                            OutlinedButton(
                                onClick = onLoadMore,
                                enabled = !state.isLoadingEntries,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    if (state.isLoadingEntries) stringResource(R.string.loading)
                                    else stringResource(R.string.load_more)
                                )
                            }
                        }
                        state.isLoadingEntries -> LinearProgressIndicator(Modifier.fillMaxWidth())
                        !state.requiresRefresh && state.entriesError == null && entries.isEmpty() ->
                            Text(
                                text = stringResource(R.string.history_empty),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                    }
                }
            }
        }
    }
}

@Composable
internal fun HistoryEntryRow(entry: TimeEntry) {
    val datePattern = stringResource(R.string.date_pattern)
    val date =
        remember(entry.startedAt, datePattern) { formatHistoryDate(entry.startedAt, datePattern) }
            ?: stringResource(R.string.unknown_date)

    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text =
                        entry.projectName?.takeIf { it.isNotBlank() }
                            ?: stringResource(R.string.no_project),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Column(
                modifier = Modifier.widthIn(max = 128.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text =
                        if (entry.isRunning) stringResource(R.string.entry_running)
                        else formatTime(entry.durationMinutes),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color =
                        if (entry.isRunning) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.End,
                )
                Text(
                    text = date,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End,
                )
            }
        }

        entry.note
            ?.takeIf { it.isNotBlank() }
            ?.let { note ->
                Text(
                    text = note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
    }
}

private fun formatHistoryDate(value: String, pattern: String): String? {
    val date = runCatching {
        OffsetDateTime.parse(value).atZoneSameInstant(ZoneId.of("Europe/Prague")).toLocalDate()
    }
        .getOrElse {
            runCatching { LocalDateTime.parse(value).toLocalDate() }.getOrNull()
        }
    return date?.format(DateTimeFormatter.ofPattern(pattern))
}

@Preview(
    name = "Historie s hlavičkou a navigací",
    showBackground = true,
    showSystemUi = true,
    widthDp = 390,
    heightDp = 844,
    apiLevel = 35,
)
@Preview(
    name = "Historie na menším displeji",
    showBackground = true,
    widthDp = 320,
    heightDp = 640,
    fontScale = 1.3f,
    apiLevel = 35,
)
@Composable
private fun HistoryPreview() {
    MainScreenPreviewContent(AppScreen.History)
}
