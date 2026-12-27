package com.notrch.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.triStateToggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.notrch.app.R
import com.notrch.app.data.Label

@Composable
fun LabelChips(labels: List<Label>, modifier: Modifier = Modifier) {
    if (labels.isEmpty()) return
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        labels.forEach { label ->
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.09f)) {
                Text(
                    label.name, Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                    style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun LabelAction(
    labels: List<Label>,
    assignments: List<Set<String>>,
    onCreate: (String) -> Label?,
    onApply: (Set<String>, Set<String>) -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    ActionIcon(R.drawable.label, R.string.labels) { open = true }
    if (!open) return
    var adding by rememberSaveable { mutableStateOf(false) }
    var add by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var remove by rememberSaveable { mutableStateOf(emptyList<String>()) }
    if (adding) {
        LabelNameDialog(null, { adding = false }) { name ->
            val created = onCreate(name) ?: return@LabelNameDialog false
            add = add + created.id
            true
        }
        return
    }
    AlertDialog(
        onDismissRequest = { open = false },
        title = { Text(stringResource(R.string.labels)) },
        text = {
            Column {
                TextButton(onClick = { adding = true }) { Text(stringResource(R.string.new_label)) }
                LazyColumn(Modifier.weight(1f, fill = false)) {
                    items(labels, key = { it.id }) { label ->
                        val id = label.id
                        val state = when {
                            id in add -> ToggleableState.On
                            id in remove -> ToggleableState.Off
                            assignments.all { id in it } -> ToggleableState.On
                            assignments.any { id in it } -> ToggleableState.Indeterminate
                            else -> ToggleableState.Off
                        }
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                .triStateToggleable(state, role = Role.Checkbox) {
                                    if (state == ToggleableState.On) {
                                        add = add - id
                                        remove = remove + id
                                    } else {
                                        remove = remove - id
                                        add = add + id
                                    }
                                },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TriStateCheckbox(state, onClick = null)
                            Text(label.name, Modifier.padding(start = 12.dp))
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { open = false; onApply(add.toSet(), remove.toSet()) }) {
                Text(stringResource(R.string.done))
            }
        },
        dismissButton = {
            TextButton(onClick = { open = false }) { Text(stringResource(R.string.cancel)) }
        },
    )
}

@Composable
fun ManageLabels(
    labels: List<Label>,
    onSave: (String?, String) -> Label?,
    onDelete: (String) -> Unit,
    close: () -> Unit,
) {
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    var deletingId by rememberSaveable { mutableStateOf<String?>(null) }
    val deleting = labels.find { it.id == deletingId }
    if (editingId != null) {
        val label = labels.find { it.id == editingId }
        LabelNameDialog(label, { editingId = null }) { onSave(label?.id, it) != null }
    } else if (deleting != null) {
        AlertDialog(
            onDismissRequest = { deletingId = null },
            title = { Text(stringResource(R.string.delete_label_question, deleting.name)) },
            text = { Text(stringResource(R.string.delete_label_info)) },
            confirmButton = {
                TextButton(onClick = { deletingId = null; onDelete(deleting.id) }) {
                    Text(stringResource(R.string.delete_label), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingId = null }) { Text(stringResource(R.string.cancel)) }
            },
        )
    } else {
        AlertDialog(
            onDismissRequest = close,
            title = { Text(stringResource(R.string.manage_labels)) },
            text = {
                LazyColumn {
                    item { TextButton(onClick = { editingId = "" }) { Text(stringResource(R.string.new_label)) } }
                    items(labels, key = { it.id }) { label ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(label.name, Modifier.weight(1f))
                            ActionIcon(R.drawable.edit, R.string.rename_label) { editingId = label.id }
                            ActionIcon(R.drawable.trash, R.string.delete_label) { deletingId = label.id }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = close) { Text(stringResource(R.string.done)) } },
        )
    }
}

@Composable
private fun LabelNameDialog(label: Label?, close: () -> Unit, save: (String) -> Boolean) {
    var name by rememberSaveable { mutableStateOf(label?.name.orEmpty()) }
    var duplicate by rememberSaveable { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = close,
        title = { Text(stringResource(if (label == null) R.string.new_label else R.string.rename_label)) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it; duplicate = false },
                label = { Text(stringResource(R.string.label_name)) },
                singleLine = true,
                isError = duplicate,
                supportingText = { if (duplicate) Text(stringResource(R.string.duplicate_label)) },
            )
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank() && !duplicate,
                onClick = { if (save(name)) close() else duplicate = true },
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = close) { Text(stringResource(R.string.cancel)) } },
    )
}
