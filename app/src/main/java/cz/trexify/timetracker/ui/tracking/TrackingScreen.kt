package cz.trexify.timetracker.ui.tracking

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import cz.trexify.timetracker.data.NewTimeEntry
import cz.trexify.timetracker.data.Project
import cz.trexify.timetracker.data.StartTimeEntry
import cz.trexify.timetracker.data.TimeEntry
import cz.trexify.timetracker.ui.tracking.manual.ManualEntryForm
import cz.trexify.timetracker.ui.tracking.timer.TimerEntryForm
import kotlinx.coroutines.delay

@Composable
fun TrackingRoute(
    email: String,
    isLoading: Boolean,
    error: String?,
    onLogout: () -> Unit,
    viewModel: TrackingViewModel,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    LaunchedEffect(lifecycle, viewModel) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                viewModel.loadProjects()
                delay(10_000)
            }
        }
    }

    TrackingScreen(
        email = email,
        isLoading = isLoading,
        error = error,
        onLogout = onLogout,
        state = state,
        onSave = viewModel::save,
        onStart = viewModel::start,
        onStop = viewModel::stop,
        onSaveAcknowledged = viewModel::acknowledgeSave,
    )
}

@Composable
fun TrackingScreen(
    email: String? = null,
    isLoading: Boolean = false,
    error: String? = null,
    onLogout: () -> Unit = {},
    state: TrackingUiState = TrackingUiState(),
    onSave: (NewTimeEntry) -> Unit = {},
    onStart: (StartTimeEntry) -> Unit = {},
    onStop: () -> Unit = {},
    onSaveAcknowledged: () -> Unit = {},
) {
    var manualMode by rememberSaveable { mutableStateOf(false) }
    val hasTimer = state.activeTimer != null
    val showManual = manualMode && !hasTimer
    val canOperate = !isLoading && !state.isSaving && !state.isLoadingProjects &&
        !state.requiresRefresh && state.savedEntry == null

    LaunchedEffect(state.savedEntry?.id) {
        if (state.savedEntry != null) onSaveAcknowledged()
    }

    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        if (email != null) {
            AccountHeader(email, !isLoading && !state.isSaving, onLogout)
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Text("Měření času", style = MaterialTheme.typography.headlineMedium)

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { manualMode = false }, enabled = canOperate && showManual) {
                    Text("Časovač")
                }

                OutlinedButton(onClick = { manualMode = true }, enabled = canOperate && !hasTimer && !showManual) {
                    Text("Ruční zadání")
                }
            }

            if (isLoading || state.isSaving || state.requiresRefresh) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }

            val message = error ?: state.projectsError ?: state.saveError
            if (message != null) {
                Text(message, color = MaterialTheme.colorScheme.error)
            }

            if (!state.requiresRefresh && state.projects.isEmpty()) {
                Text("Nejsou dostupné žádné aktivní projekty.")
            }

            key(state.lastSavedEntry?.id) {
                val drafts = rememberSaveableStateHolder()

                drafts.SaveableStateProvider(if (showManual) "manual" else "timer") {
                    if (showManual) {
                        ManualEntryForm(state.projects, canOperate, onSave)
                    } else {
                        TimerEntryForm(state.projects, state.activeTimer, canOperate, onStart, onStop)
                    }
                }
            }

            state.lastSavedEntry?.let { SavedEntrySummary(it) }
        }
    }
}

@Preview(name = "Měření času", showBackground = true, widthDp = 390, heightDp = 844, apiLevel = 35)
@Composable
private fun TrackingPreview() {
    MaterialTheme {
        TrackingScreen(
            state = TrackingUiState(projects = listOf(Project(1, "Ukázkový web", true)), requiresRefresh = false),
        )
    }
}

@Composable
private fun AccountHeader(email: String, enabled: Boolean, onLogout: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(email, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)

        TextButton(onClick = onLogout, enabled = enabled) {
            Text("Odhlásit se")
        }
    }
}

@Composable
private fun SavedEntrySummary(entry: TimeEntry) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        HorizontalDivider()
        Text("Poslední uložený záznam", style = MaterialTheme.typography.titleSmall)
        Text("${entry.projectName.orEmpty()} · ${entry.title}")
        Text("${entry.startedAt.take(10)} · ${formatElapsedTime(entry.durationMinutes * 60_000)}")

        if (!entry.note.isNullOrBlank()) {
            Text(entry.note)
        }
    }
}
