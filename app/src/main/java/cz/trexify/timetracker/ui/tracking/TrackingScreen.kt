package cz.trexify.timetracker.ui.tracking

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import cz.trexify.timetracker.AppContainer
import cz.trexify.timetracker.R
import cz.trexify.timetracker.data.NewTimeEntry
import cz.trexify.timetracker.data.StartTimeEntry
import cz.trexify.timetracker.data.TimeEntry
import cz.trexify.timetracker.ui.MainScreenPreviewContent
import cz.trexify.timetracker.ui.components.AppScreen
import cz.trexify.timetracker.ui.projects.ProjectsUiState
import cz.trexify.timetracker.ui.projects.ProjectsViewModel
import cz.trexify.timetracker.ui.tracking.manual.ManualEntryForm
import cz.trexify.timetracker.ui.tracking.timer.TimerEntryForm

@Composable
internal fun TrackingRoute(
    container: AppContainer,
    userId: Long,
    projectsViewModel: ProjectsViewModel,
    isLoading: Boolean,
) {
    val repository = container.trackingRepository
    val factory =
        remember(repository) {
            viewModelFactory { initializer { TrackingViewModel(repository) } }
        }
    val model: TrackingViewModel = viewModel(key = "tracking:$userId", factory = factory)
    val state by model.state.collectAsStateWithLifecycle()
    val projectsState by projectsViewModel.state.collectAsStateWithLifecycle()

    TrackingScreen(
        isLoading = isLoading,
        state = state,
        projectsState = projectsState,
        onRefresh = {
            projectsViewModel.loadProjects()
            model.refreshTracking()
        },
        onSave = model::save,
        onStart = model::start,
        onStop = model::stop,
        onSaveAcknowledged = model::acknowledgeSave,
    )
}

@Composable
fun TrackingScreen(
    isLoading: Boolean = false,
    state: TrackingUiState = TrackingUiState(),
    projectsState: ProjectsUiState = ProjectsUiState(),
    onRefresh: (() -> Unit)? = null,
    onSave: (NewTimeEntry) -> Unit = {},
    onStart: (StartTimeEntry) -> Unit = {},
    onStop: () -> Unit = {},
    onSaveAcknowledged: () -> Unit = {},
) {
    if (onRefresh != null) {
        val lifecycle = LocalLifecycleOwner.current.lifecycle
        val refresh by rememberUpdatedState(onRefresh)

        LaunchedEffect(lifecycle) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                refresh?.invoke()
            }
        }
    }

    var manualMode by rememberSaveable { mutableStateOf(false) }
    val hasTimer = state.activeTimer != null
    val showManual = manualMode && !hasTimer
    val projects = projectsState.projects.filter { it.isActive }
    val canOperate =
        !isLoading &&
            !state.isSaving &&
            !state.isRefreshing &&
            !state.requiresRefresh &&
            state.savedEntry == null &&
            projectsState.isLoaded &&
            !projectsState.isLoading

    LaunchedEffect(state.savedEntry?.id) {
        if (state.savedEntry != null) onSaveAcknowledged()
    }

    Column(
        modifier =
            Modifier.fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            OutlinedButton(
                onClick = { manualMode = false },
                enabled = canOperate && showManual,
                modifier = Modifier.weight(1f),
            ) {
                Text(stringResource(R.string.tracking_timer))
            }

            OutlinedButton(
                onClick = { manualMode = true },
                enabled = canOperate && !hasTimer && !showManual,
                modifier = Modifier.weight(1f),
            ) {
                Text(stringResource(R.string.tracking_manual))
            }
        }

        if (isLoading || state.isSaving || state.requiresRefresh || projectsState.isLoading) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
        }

        val message = projectsState.error ?: state.refreshError ?: state.saveError
        if (message != null) {
            Text(message.asString(), color = MaterialTheme.colorScheme.error)

            if (onRefresh != null && (state.requiresRefresh || projectsState.error != null)) {
                OutlinedButton(
                    onClick = onRefresh,
                    enabled =
                        !isLoading &&
                            !state.isSaving &&
                            !state.isRefreshing &&
                            !projectsState.isLoading,
                ) {
                    Text(stringResource(R.string.retry))
                }
            }
        }

        if (projectsState.isLoaded && projects.isEmpty()) {
            Text(stringResource(R.string.tracking_no_projects))
        }

        key(state.lastSavedEntry?.id) {
            val drafts = rememberSaveableStateHolder()

            drafts.SaveableStateProvider(if (showManual) "manual" else "timer") {
                if (showManual) {
                    ManualEntryForm(projects, canOperate, onSave)
                } else {
                    TimerEntryForm(projects, state.activeTimer, canOperate, onStart, onStop)
                }
            }
        }

        state.lastSavedEntry?.let { SavedEntrySummary(it) }
    }
}

@Composable
private fun SavedEntrySummary(entry: TimeEntry) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        HorizontalDivider()
        Text(
            stringResource(R.string.tracking_last_saved),
            style = MaterialTheme.typography.titleSmall,
        )
        Text(stringResource(R.string.project_and_title, entry.projectName.orEmpty(), entry.title))
        Text(
            stringResource(
                R.string.date_and_duration,
                entry.startedAt.take(10),
                formatElapsedTime(entry.durationMinutes * 60_000),
            )
        )

        if (!entry.note.isNullOrBlank()) {
            Text(entry.note)
        }
    }
}

@Preview(
    name = "Měření s hlavičkou a navigací",
    showBackground = true,
    showSystemUi = true,
    widthDp = 390,
    heightDp = 844,
    apiLevel = 35,
)
@Composable
private fun TrackingPreview() {
    MainScreenPreviewContent(AppScreen.Tracking)
}
