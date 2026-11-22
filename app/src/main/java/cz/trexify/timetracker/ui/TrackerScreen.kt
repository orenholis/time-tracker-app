package cz.trexify.timetracker.ui

import android.os.SystemClock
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
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun TrackScreen(
    email: String? = null,
    isLoading: Boolean = false,
    error: String? = null,
    onLogout: () -> Unit = {},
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

                TextButton(onClick = onLogout, enabled = !isLoading) {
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

        TrackContent(Modifier.weight(1f))
    }
}

fun formatElapsedTime(elapsedMillis: Long): String {
    val totalSeconds = elapsedMillis.coerceAtLeast(0) / 1000
    val hours = totalSeconds / 3600
    val minutes = totalSeconds / 60 % 60
    val seconds = totalSeconds % 60

    return String.format(Locale.ROOT, "%02d:%02d:%02d", hours, minutes, seconds)
}

internal fun manualDurationMillis(hours: String, minutes: String): Long? {
    val parsedHours = if (hours.isEmpty()) 0 else hours.toIntOrNull() ?: return null
    val parsedMinutes = if (minutes.isEmpty()) 0 else minutes.toIntOrNull() ?: return null

    if (parsedHours !in 0..999 || parsedMinutes !in 0..59) return null

    return ((parsedHours * 60L + parsedMinutes) * 60_000).takeIf { it > 0 }
}

@Composable
fun TrackContent(modifier: Modifier = Modifier) {
    var isRunning by rememberSaveable { mutableStateOf(false) }
    var entryName by rememberSaveable { mutableStateOf("") }
    var project by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var startedAtMillis by rememberSaveable { mutableLongStateOf(0L) }
    var elapsedMillis by rememberSaveable { mutableLongStateOf(0L) }
    var isManual by rememberSaveable { mutableStateOf(false) }
    var hours by rememberSaveable { mutableStateOf("") }
    var minutes by rememberSaveable { mutableStateOf("") }
    var date by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }
    var completedSummary by rememberSaveable { mutableStateOf<String?>(null) }

    val duration = if (isManual) manualDurationMillis(hours, minutes) else elapsedMillis
    val validDate = runCatching { LocalDate.parse(date, DateTimeFormatter.ISO_LOCAL_DATE) }.isSuccess
    val canComplete = entryName.isNotBlank() && project.isNotBlank() &&
        validDate && duration != null && duration >= 1000
    val hasTimer = isRunning || elapsedMillis > 0
    val hasDraft = hasTimer || entryName.isNotBlank() || note.isNotBlank() ||
        hours.isNotBlank() || minutes.isNotBlank()

    fun currentElapsedMillis(): Long = if (isRunning) {
        SystemClock.elapsedRealtime() - startedAtMillis
    } else {
        elapsedMillis
    }

    fun toggleTimer() {
        if (isRunning) {
            elapsedMillis = currentElapsedMillis()
        } else {
            startedAtMillis = SystemClock.elapsedRealtime() - elapsedMillis
        }

        isRunning = !isRunning
    }

    fun resetEntry() {
        isRunning = false
        elapsedMillis = 0
        startedAtMillis = 0
        entryName = ""
        note = ""
        hours = ""
        minutes = ""
        date = LocalDate.now().toString()
    }

    fun completeEntry() {
        val finalDuration = if (isManual) duration ?: 0 else currentElapsedMillis()

        completedSummary = buildString {
            append("$project · ${entryName.trim()}\n$date · ${formatElapsedTime(finalDuration)}")

            if (note.isNotBlank()) {
                append("\n${note.trim()}")
            }
        }

        resetEntry()
    }

    LaunchedEffect(isRunning) {
        while (isRunning) {
            elapsedMillis = currentElapsedMillis()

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
        )

        ProjectPicker(
            project = project,
            onProjectChange = { project = it },
        )

        OutlinedTextField(
            value = entryName,
            onValueChange = { entryName = it },
            label = { Text("Název záznamu") },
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
            )
        } else {
            TimerControls(
                isRunning = isRunning,
                hasTimer = hasTimer,
                elapsedMillis = elapsedMillis,
                onToggle = ::toggleTimer,
            )
        }

        OutlinedTextField(
            value = note,
            onValueChange = { note = it },
            label = { Text("Popis práce (nepovinný)") },
            minLines = 2,
            maxLines = 4,
            modifier = Modifier.fillMaxWidth(),
        )

        Button(
            onClick = ::completeEntry,
            enabled = canComplete,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Dokončit záznam")
        }

        if (hasDraft) {
            TextButton(
                onClick = { confirmDiscard = true },
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) {
                Text("Zahodit rozpracovaný záznam")
            }
        }

        Text(
            "Záznamy jsou zatím pouze v paměti. Do CRM se neukládají.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        completedSummary?.let { summary ->
            HorizontalDivider()
            Text("Poslední dokončený záznam", style = MaterialTheme.typography.titleSmall)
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
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = { onModeChange(false) }, enabled = isManual) {
            Text("Časovač")
        }

        OutlinedButton(onClick = { onModeChange(true) }, enabled = !isManual && !hasTimer) {
            Text("Ruční zadání")
        }
    }
}

@Composable
private fun ProjectPicker(
    project: String,
    onProjectChange: (String) -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }

    Column {
        OutlinedButton(
            onClick = { expanded = true },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(project.ifBlank { "Vyber projekt" })
        }

        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            listOf("Ukázkový projekt A", "Ukázkový projekt B").forEach { name ->
                DropdownMenuItem(
                    text = { Text(name) },
                    onClick = {
                        onProjectChange(name)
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
) {
    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        OutlinedTextField(
            value = date,
            onValueChange = onDateChange,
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
                modifier = Modifier.weight(1f),
            )

            DurationField(
                value = minutes,
                onValueChange = onMinutesChange,
                label = "Minuty (0–59)",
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
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        modifier = modifier,
    )
}

@Composable
private fun TimerControls(
    isRunning: Boolean,
    hasTimer: Boolean,
    elapsedMillis: Long,
    onToggle: () -> Unit,
) {
    val action = when {
        isRunning -> "Pozastavit"
        hasTimer -> "Pokračovat"
        else -> "Spustit"
    }

    val status = when {
        isRunning -> "Probíhá měření"
        hasTimer -> "Pozastaveno"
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
            shape = CircleShape,
            modifier = Modifier
                .size(96.dp)
                .semantics { contentDescription = action },
        ) {
            Text(
                if (isRunning) "Ⅱ" else "▶",
                style = MaterialTheme.typography.headlineLarge,
            )
        }

        Text(
            text = formatElapsedTime(elapsedMillis),
            style = MaterialTheme.typography.displaySmall,
            fontFamily = FontFamily.Monospace,
        )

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
            TrackScreen()
        }
    }
}
