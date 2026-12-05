package cz.trexify.timetracker.ui.tracking.shared

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cz.trexify.timetracker.R
import cz.trexify.timetracker.data.Project

@Composable
internal fun EntryDetails(
    projects: List<Project>,
    project: Project?,
    title: String,
    note: String,
    enabled: Boolean,
    onProjectChange: (Project) -> Unit = {},
    onTitleChange: (String) -> Unit = {},
    onNoteChange: (String) -> Unit = {},
) {
    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        ProjectPicker(projects, project, onProjectChange, enabled && projects.isNotEmpty())

        OutlinedTextField(
            value = title,
            onValueChange = onTitleChange,
            label = { Text(stringResource(R.string.entry_title_label)) },
            enabled = enabled,
            isError = title.trim().length > 255,
            supportingText = { Text(stringResource(R.string.entry_title_hint)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        OutlinedTextField(
            value = note,
            onValueChange = onNoteChange,
            label = { Text(stringResource(R.string.entry_note_label)) },
            enabled = enabled,
            minLines = 2,
            maxLines = 4,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ProjectPicker(
    projects: List<Project>,
    project: Project?,
    onProjectChange: (Project) -> Unit,
    enabled: Boolean,
    onAllProjectsSelected: (() -> Unit)? = null,
) {
    var expanded by remember { mutableStateOf(false) }

    LaunchedEffect(enabled) {
        if (!enabled) expanded = false
    }

    ExposedDropdownMenuBox(
        expanded = expanded && enabled,
        onExpandedChange = { expanded = it && enabled },
        modifier = Modifier.fillMaxWidth(),
    ) {
        OutlinedTextField(
            value =
                project?.name
                    ?: if (onAllProjectsSelected != null) stringResource(R.string.all_projects)
                    else "",
            onValueChange = {},
            readOnly = true,
            enabled = enabled,
            singleLine = true,
            label = { Text(stringResource(R.string.project_label)) },
            placeholder = { Text(stringResource(R.string.project_placeholder)) },
            trailingIcon = {
                ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded && enabled)
            },
            modifier =
                Modifier.fillMaxWidth()
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = enabled),
        )

        ExposedDropdownMenu(
            expanded = expanded && enabled,
            onDismissRequest = { expanded = false },
            modifier = Modifier.heightIn(max = 320.dp),
        ) {
            val items = if (onAllProjectsSelected != null) listOf(null) + projects else projects

            items.forEach { item ->
                val isSelected = item?.id == project?.id

                DropdownMenuItem(
                    text = {
                        Text(
                            text = item?.name ?: stringResource(R.string.all_projects),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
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
                    modifier = Modifier.semantics { selected = isSelected },
                    onClick = {
                        if (item == null) onAllProjectsSelected?.invoke() else onProjectChange(item)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Stable
internal class EntryDraft(projectId: Long? = null, title: String = "", note: String = "") {
    var projectId by mutableStateOf(projectId)
    var title by mutableStateOf(title)
    var note by mutableStateOf(note)

    val hasChanges: Boolean
        get() = title.isNotBlank() || note.isNotBlank() || projectId != null

    val hasValidTitle: Boolean
        get() = title.isNotBlank() && title.trim().length <= 255

    fun clear() {
        projectId = null
        title = ""
        note = ""
    }

    companion object {
        val Saver =
            listSaver<EntryDraft, Any>(
                save = { listOf(it.projectId ?: 0L, it.title, it.note) },
                restore = {
                    EntryDraft(
                        (it[0] as Long).takeIf { id -> id != 0L },
                        it[1] as String,
                        it[2] as String,
                    )
                },
            )
    }
}

@Composable
internal fun rememberEntryDraft(): EntryDraft =
    rememberSaveable(saver = EntryDraft.Saver) { EntryDraft() }

@Composable
internal fun DiscardDraftButton(enabled: Boolean, onDiscard: () -> Unit) {
    var showDialog by rememberSaveable { mutableStateOf(false) }

    TextButton(onClick = { showDialog = true }, enabled = enabled) {
        Text(stringResource(R.string.discard_draft))
    }

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text(stringResource(R.string.discard_title)) },
            text = { Text(stringResource(R.string.discard_description)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDiscard()
                        showDialog = false
                    }
                ) {
                    Text(stringResource(R.string.discard))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) {
                    Text(stringResource(R.string.continue_editing))
                }
            },
        )
    }
}
