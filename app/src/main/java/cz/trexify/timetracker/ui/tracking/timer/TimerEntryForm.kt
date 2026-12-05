package cz.trexify.timetracker.ui.tracking.timer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import cz.trexify.timetracker.R
import cz.trexify.timetracker.data.Project
import cz.trexify.timetracker.data.StartTimeEntry
import cz.trexify.timetracker.data.TimeEntry
import cz.trexify.timetracker.ui.tracking.formatElapsedTime
import cz.trexify.timetracker.ui.tracking.shared.DiscardDraftButton
import cz.trexify.timetracker.ui.tracking.shared.EntryDetails
import cz.trexify.timetracker.ui.tracking.shared.rememberEntryDraft
import cz.trexify.timetracker.ui.tracking.timerElapsedMillis
import java.time.Instant
import kotlinx.coroutines.delay

@Composable
internal fun TimerEntryForm(
    projects: List<Project>,
    activeTimer: TimeEntry?,
    enabled: Boolean,
    onStart: (StartTimeEntry) -> Unit,
    onStop: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        if (activeTimer != null) {
            EntryDetails(
                projects = projects,
                project =
                    Project(
                        activeTimer.projectId ?: 0,
                        activeTimer.projectName ?: stringResource(R.string.no_project),
                        true,
                    ),
                title = activeTimer.title,
                note = activeTimer.note.orEmpty(),
                enabled = false,
            )

            TimerControls(activeTimer, enabled, onStop)
        } else {
            val draft = rememberEntryDraft()
            val project = projects.find { it.id == draft.projectId }

            EntryDetails(
                projects = projects,
                project = project,
                title = draft.title,
                note = draft.note,
                enabled = enabled,
                onProjectChange = { draft.projectId = it.id },
                onTitleChange = { draft.title = it },
                onNoteChange = { draft.note = it },
            )

            TimerControls(null, enabled && project != null && draft.hasValidTitle) {
                val selected = project ?: return@TimerControls
                onStart(
                    StartTimeEntry(
                        selected.id,
                        draft.title.trim(),
                        draft.note.trim().ifBlank { null },
                    )
                )
            }

            if (draft.hasChanges) {
                DiscardDraftButton(enabled, draft::clear)
            }
        }
    }
}

@Composable
private fun TimerControls(timer: TimeEntry?, enabled: Boolean, onClick: () -> Unit) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var now by remember { mutableStateOf(Instant.now()) }
    val action =
        if (timer != null) stringResource(R.string.stop_timer)
        else stringResource(R.string.start_timer)

    LaunchedEffect(timer, lifecycle) {
        if (timer == null) return@LaunchedEffect

        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                now = Instant.now()
                delay(200)
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Button(
            onClick = onClick,
            enabled = enabled,
            shape = CircleShape,
            contentPadding = PaddingValues(0.dp),
            modifier = Modifier.size(96.dp).semantics { contentDescription = action },
        ) {
            if (timer != null) {
                Box(
                    modifier =
                        Modifier.size(22.dp)
                            .background(LocalContentColor.current, RoundedCornerShape(2.dp))
                )
            } else {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(36.dp),
                )
            }
        }

        Text(
            text = formatElapsedTime(timer?.let { timerElapsedMillis(it, now) } ?: 0),
            style = MaterialTheme.typography.displaySmall,
            fontFamily = FontFamily.Monospace,
        )
    }
}
