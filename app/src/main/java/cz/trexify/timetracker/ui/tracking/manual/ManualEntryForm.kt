package cz.trexify.timetracker.ui.tracking.manual

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import cz.trexify.timetracker.R
import cz.trexify.timetracker.data.NewTimeEntry
import cz.trexify.timetracker.data.Project
import cz.trexify.timetracker.ui.tracking.manualDurationMillis
import cz.trexify.timetracker.ui.tracking.shared.DiscardDraftButton
import cz.trexify.timetracker.ui.tracking.shared.EntryDetails
import cz.trexify.timetracker.ui.tracking.shared.rememberEntryDraft
import java.time.LocalDate
import java.time.ZoneId

@Composable
internal fun ManualEntryForm(
    projects: List<Project>,
    enabled: Boolean,
    onSave: (NewTimeEntry) -> Unit,
) {
    val draft = rememberEntryDraft()
    var hours by rememberSaveable { mutableStateOf("") }
    var minutes by rememberSaveable { mutableStateOf("") }
    var date by rememberSaveable { mutableStateOf(today()) }

    val project = projects.find { it.id == draft.projectId }
    val duration = manualDurationMillis(hours, minutes)
    val validDate = runCatching { LocalDate.parse(date) }.isSuccess
    val canSave = enabled && project != null && draft.hasValidTitle && validDate && duration != null

    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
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

        ManualTimeFields(
            date = date,
            hours = hours,
            minutes = minutes,
            validDate = validDate,
            validDuration = duration != null,
            onDateChange = { date = it },
            onHoursChange = { hours = it },
            onMinutesChange = { minutes = it },
            enabled = enabled,
        )

        Button(
            enabled = canSave,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                val selected = project ?: return@Button
                val durationMillis = duration ?: return@Button

                onSave(
                    NewTimeEntry(
                        projectId = selected.id,
                        title = draft.title.trim(),
                        note = draft.note.trim().ifBlank { null },
                        startedAt = "${date}T00:00:00",
                        durationMinutes = durationMillis / 60_000,
                    )
                )
            },
        ) {
            Text(stringResource(R.string.save_entry))
        }

        if (draft.hasChanges || hours.isNotBlank() || minutes.isNotBlank() || date != today()) {
            DiscardDraftButton(enabled) {
                draft.clear()
                hours = ""
                minutes = ""
                date = today()
            }
        }
    }
}

private fun today(): String = LocalDate.now(ZoneId.of("Europe/Prague")).toString()

@Composable
private fun ManualTimeFields(
    date: String,
    hours: String,
    minutes: String,
    validDate: Boolean,
    validDuration: Boolean,
    onDateChange: (String) -> Unit,
    onHoursChange: (String) -> Unit,
    onMinutesChange: (String) -> Unit,
    enabled: Boolean,
) {
    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        OutlinedTextField(
            value = date,
            onValueChange = onDateChange,
            enabled = enabled,
            label = { Text(stringResource(R.string.date_label)) },
            supportingText = { Text(stringResource(R.string.date_hint)) },
            isError = !validDate,
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            DurationField(
                value = hours,
                onValueChange = onHoursChange,
                label = stringResource(R.string.hours_label),
                enabled = enabled,
                modifier = Modifier.weight(1f),
            )

            DurationField(
                value = minutes,
                onValueChange = onMinutesChange,
                label = stringResource(R.string.minutes_label),
                enabled = enabled,
                modifier = Modifier.weight(1f),
            )
        }

        if (!validDuration && (hours.isNotEmpty() || minutes.isNotEmpty())) {
            Text(
                stringResource(R.string.duration_invalid),
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun DurationField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        enabled = enabled,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        modifier = modifier,
    )
}
