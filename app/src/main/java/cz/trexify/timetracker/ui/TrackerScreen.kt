package cz.trexify.timetracker.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import cz.trexify.timetracker.data.NewTimeEntry
import cz.trexify.timetracker.data.Project
import cz.trexify.timetracker.data.StartTimeEntry
import cz.trexify.timetracker.data.TimeEntry
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.Instant
import java.time.Duration
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun TrackingRoute(
    email: String,
    isLoading: Boolean,
    error: String?,
    onLogout: () -> Unit,
    viewModel: TrackingViewModel = viewModel(key = "tracking:$email"),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.loadProjects()
        }

        lifecycleOwner.lifecycle.addObserver(observer)
        viewModel.loadProjects()

        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    TrackScreen(
        email = email,
        isLoading = isLoading,
        error = error,
        onLogout = onLogout,
        trackingState = state,
        onReloadProjects = viewModel::loadProjects,
        onSave = viewModel::save,
        onStart = viewModel::start,
        onStop = viewModel::stop,
        onSaveAcknowledged = viewModel::acknowledgeSave,
    )
}

@Composable
fun TrackScreen(
    email: String? = null,
    isLoading: Boolean = false,
    error: String? = null,
    onLogout: () -> Unit = {},
    trackingState: TrackingUiState = TrackingUiState(),
    onReloadProjects: () -> Unit = {},
    onSave: (NewTimeEntry) -> Unit = {},
    onStart: (StartTimeEntry) -> Unit = {},
    onStop: () -> Unit = {},
    onSaveAcknowledged: () -> Unit = {},
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding(),
    ) {
        if (email != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = email,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall,
                )

                TextButton(onClick = onLogout, enabled = !isLoading && !trackingState.isSaving) {
                    Text("Odhlásit se")
                }
            }
        }

        if (isLoading) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
        }

        if (error != null) {
            Text(
                text = error,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(24.dp),
            )
        }

        TrackContent(
            modifier = Modifier.weight(1f),
            state = trackingState,
            enabled = !isLoading,
            onReloadProjects = onReloadProjects,
            onSave = onSave,
            onStart = onStart,
            onStop = onStop,
            onSaveAcknowledged = onSaveAcknowledged,
        )
    }
}

fun formatElapsedTime(elapsedMillis: Long): String {
    val totalSeconds = elapsedMillis.coerceAtLeast(0) / 1000
    val hours = totalSeconds / 3600
    val minutes = totalSeconds / 60 % 60
    val seconds = totalSeconds % 60

    return String.format(Locale.ROOT, "%02d:%02d:%02d", hours, minutes, seconds)
}

internal fun timerElapsedMillis(entry: TimeEntry, now: Instant = Instant.now()): Long {
    val start = LocalDateTime.parse(entry.startedAt).atZone(ZoneId.of("Europe/Prague")).toInstant()

    return Duration.between(start, now).toMillis().coerceAtLeast(0)
}

internal fun manualDurationMillis(hours: String, minutes: String): Long? {
    val parsedHours = if (hours.isEmpty()) 0 else hours.toIntOrNull() ?: return null
    val parsedMinutes = if (minutes.isEmpty()) 0 else minutes.toIntOrNull() ?: return null

    if (parsedHours !in 0..999 || parsedMinutes !in 0..59) return null

    return ((parsedHours * 60L + parsedMinutes) * 60_000).takeIf { it > 0 }
}

@Composable
fun TrackContent(
    modifier: Modifier = Modifier,
    state: TrackingUiState = TrackingUiState(),
    enabled: Boolean = true,
    onReloadProjects: () -> Unit = {},
    onSave: (NewTimeEntry) -> Unit = {},
    onStart: (StartTimeEntry) -> Unit = {},
    onStop: () -> Unit = {},
    onSaveAcknowledged: () -> Unit = {},
) {
    var entryName by rememberSaveable { mutableStateOf("") }
    var projectId by rememberSaveable { mutableStateOf<Long?>(null) }
    var note by rememberSaveable { mutableStateOf("") }
    var elapsedMillis by rememberSaveable { mutableLongStateOf(0L) }
    var isManual by rememberSaveable { mutableStateOf(false) }
    var hours by rememberSaveable { mutableStateOf("") }
    var minutes by rememberSaveable { mutableStateOf("") }
    var date by rememberSaveable {
        mutableStateOf(LocalDate.now(ZoneId.of("Europe/Prague")).toString())
    }
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }
    var completedSummary by rememberSaveable { mutableStateOf<String?>(null) }

    val activeTimer = state.activeTimer
    val hasTimer = activeTimer != null
    val duration = manualDurationMillis(hours, minutes)
    val validDate = runCatching { LocalDate.parse(date, DateTimeFormatter.ISO_LOCAL_DATE) }.isSuccess
    val project = state.projects.find { it.id == projectId }
    val canOperate = enabled && !state.isSaving && !state.isLoadingProjects &&
        !state.requiresRefresh && state.savedEntry == null
    val editable = canOperate && !hasTimer
    val canStart = editable && project != null && entryName.isNotBlank() && entryName.trim().length <= 255
    val canComplete = canStart && validDate && duration != null && duration >= 60_000
    val hasDraft = hasTimer || entryName.isNotBlank() || note.isNotBlank() ||
        hours.isNotBlank() || minutes.isNotBlank()

    fun resetEntry() {
        elapsedMillis = 0
        entryName = ""
        note = ""
        hours = ""
        minutes = ""
        date = LocalDate.now(ZoneId.of("Europe/Prague")).toString()
    }

    fun completeEntry() {
        val selectedProject = project ?: return
        val finalDuration = duration ?: return

        onSave(
            NewTimeEntry(
                projectId = selectedProject.id,
                title = entryName.trim(),
                note = note.trim().ifBlank { null },
                startedAt = "${date}T00:00:00",
                durationMinutes = finalDuration / 60_000,
            )
        )
    }

    fun startTimer() {
        val selectedProject = project ?: return

        onStart(StartTimeEntry(selectedProject.id, entryName.trim(), note.trim().ifBlank { null }))
    }

    LaunchedEffect(state.savedEntry?.id) {
        val saved = state.savedEntry ?: return@LaunchedEffect

        completedSummary = buildString {
            append("${saved.projectName.orEmpty()} · ${saved.title}")
            append("\n${saved.startedAt.take(10)} · ${formatElapsedTime(saved.durationMinutes * 60_000)}")

            if (!saved.note.isNullOrBlank()) {
                append("\n${saved.note}")
            }
        }

        resetEntry()
        onSaveAcknowledged()
    }

    LaunchedEffect(activeTimer) {
        if (activeTimer == null) {
            elapsedMillis = 0
            return@LaunchedEffect
        }

        isManual = false
        projectId = activeTimer.projectId
        entryName = activeTimer.title
        note = activeTimer.note.orEmpty()

        while (true) {
            elapsedMillis = timerElapsedMillis(activeTimer)
            delay(200)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Text("Měření času", style = MaterialTheme.typography.headlineMedium)

        EntryModeSelector(
            isManual = isManual,
            hasTimer = hasTimer,
            onModeChange = { isManual = it },
            enabled = editable,
        )

        if (state.isLoadingProjects) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
        }

        if (state.projectsError != null) {
            Text(state.projectsError, color = MaterialTheme.colorScheme.error)
        } else if (!state.isLoadingProjects && state.projects.isEmpty()) {
            Text("Nejsou dostupné žádné aktivní projekty.")
        }

        TextButton(
            onClick = onReloadProjects,
            enabled = enabled && !state.isSaving && !state.isLoadingProjects,
        ) {
            Text("Obnovit projekty a stav měření")
        }

        if (state.requiresRefresh && !state.isLoadingProjects) {
            Text("Před další akcí je potřeba ověřit stav měření na serveru.")
        }

        ProjectPicker(
            projects = state.projects,
            project = project ?: activeTimer?.let {
                Project(it.projectId ?: 0, it.projectName ?: "Bez projektu", true)
            },
            onProjectChange = { projectId = it.id },
            enabled = editable && !state.isLoadingProjects && state.projects.isNotEmpty(),
        )

        OutlinedTextField(
            value = entryName,
            onValueChange = { entryName = it },
            label = { Text("Název záznamu") },
            enabled = editable,
            isError = entryName.trim().length > 255,
            supportingText = { Text("Nejvýše 255 znaků") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        if (isManual) {
            ManualTimeFields(
                date = date,
                hours = hours,
                minutes = minutes,
                validDate = validDate,
                validDuration = duration != null,
                onDateChange = { date = it },
                onHoursChange = { hours = it },
                onMinutesChange = { minutes = it },
                enabled = editable,
            )
        } else {
            TimerControls(
                isRunning = hasTimer,
                elapsedMillis = elapsedMillis,
                onToggle = if (hasTimer) onStop else ::startTimer,
                enabled = if (hasTimer) canOperate else canStart,
            )
        }

        OutlinedTextField(
            value = note,
            onValueChange = { note = it },
            label = { Text("Popis práce (nepovinný)") },
            enabled = editable,
            minLines = 2,
            maxLines = 4,
            modifier = Modifier.fillMaxWidth(),
        )

        if (isManual) {
            Button(
                onClick = ::completeEntry,
                enabled = canComplete,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (state.isSaving) "Ukládání…" else "Uložit záznam")
            }
        }

        if (hasDraft && !hasTimer) {
            TextButton(
                onClick = { confirmDiscard = true },
                enabled = editable,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) {
                Text("Zahodit rozpracovaný záznam")
            }
        }

        Text(
            "Spuštěné měření běží na serveru i při zavření aplikace. Server délku zaokrouhluje na celé minuty.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (state.isSaving) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
        }

        if (state.saveError != null) {
            Text(state.saveError, color = MaterialTheme.colorScheme.error)
        }

        completedSummary?.let { summary ->
            HorizontalDivider()
            Text("Poslední uložený záznam", style = MaterialTheme.typography.titleSmall)
            Text(summary)
        }
    }

    if (confirmDiscard) {
        DiscardEntryDialog(
            onConfirm = {
                resetEntry()
                confirmDiscard = false
            },
            onDismiss = { confirmDiscard = false },
        )
    }
}

@Composable
private fun EntryModeSelector(
    isManual: Boolean,
    hasTimer: Boolean,
    onModeChange: (Boolean) -> Unit,
    enabled: Boolean,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = { onModeChange(false) }, enabled = enabled && isManual) {
            Text("Časovač")
        }

        OutlinedButton(onClick = { onModeChange(true) }, enabled = enabled && !isManual && !hasTimer) {
            Text("Ruční zadání")
        }
    }
}

@Composable
private fun ProjectPicker(
    projects: List<Project>,
    project: Project?,
    onProjectChange: (Project) -> Unit,
    enabled: Boolean,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }

    Column {
        OutlinedButton(
            onClick = { expanded = true },
            enabled = enabled,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(project?.name ?: "Vyber projekt")
        }

        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            projects.forEach { item ->
                DropdownMenuItem(
                    text = { Text(item.name) },
                    onClick = {
                        onProjectChange(item)
                        expanded = false
                    },
                )
            }
        }
    }
}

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
            label = { Text("Datum") },
            supportingText = { Text("RRRR-MM-DD") },
            isError = !validDate,
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            DurationField(
                value = hours,
                onValueChange = onHoursChange,
                label = "Hodiny (0–999)",
                enabled = enabled,
                modifier = Modifier.weight(1f),
            )

            DurationField(
                value = minutes,
                onValueChange = onMinutesChange,
                label = "Minuty (0–59)",
                enabled = enabled,
                modifier = Modifier.weight(1f),
            )
        }

        if (!validDuration && (hours.isNotEmpty() || minutes.isNotEmpty())) {
            Text(
                "Zadej kladnou délku v uvedeném rozsahu.",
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

@Composable
private fun TimerControls(
    isRunning: Boolean,
    elapsedMillis: Long,
    onToggle: () -> Unit,
    enabled: Boolean,
) {
    val action = when {
        isRunning -> "Zastavit a uložit"
        else -> "Spustit"
    }

    val status = when {
        isRunning -> "Probíhá měření"
        else -> "Připraveno ke spuštění"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Button(
            onClick = onToggle,
            enabled = enabled,
            shape = CircleShape,
            modifier = Modifier
                .size(96.dp)
                .semantics { contentDescription = action },
        ) {
            Text(
                if (isRunning) "■" else "▶",
                style = MaterialTheme.typography.headlineLarge,
            )
        }

        Text(
            text = formatElapsedTime(elapsedMillis),
            style = MaterialTheme.typography.displaySmall,
            fontFamily = FontFamily.Monospace,
        )

        Text(action, style = MaterialTheme.typography.titleMedium)
        Text(status, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun DiscardEntryDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Zahodit záznam?") },
        text = { Text("Naměřený čas a vyplněné údaje tohoto záznamu se odstraní.") },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("Zahodit")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Pokračovat v úpravách")
            }
        },
    )
}

@Preview(
    name = "Měření času",
    showBackground = true,
    widthDp = 390,
    heightDp = 844,
    apiLevel = 35,
)
@Composable
private fun TrackPreview() {
    MaterialTheme {
        Surface {
            TrackScreen(
                trackingState = TrackingUiState(
                    projects = listOf(Project(1, "Ukázkový web", true)),
                ),
            )
        }
    }
}
