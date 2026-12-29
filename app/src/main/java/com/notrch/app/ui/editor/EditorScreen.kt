package com.notrch.app.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarDuration
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.notrch.app.Move
import com.notrch.app.NotesViewModel
import com.notrch.app.data.NoteImage
import com.notrch.app.ui.images.ImageGallery
import com.notrch.app.ui.images.ImagePicker
import com.notrch.app.R
import com.notrch.app.data.ChecklistItem
import com.notrch.app.data.Note
import com.notrch.app.data.NoteColor
import com.notrch.app.data.Label
import com.notrch.app.ui.LabelAction
import com.notrch.app.ui.LabelChips
import com.notrch.app.ui.ActionIcon
import com.notrch.app.ui.ArchiveAction
import com.notrch.app.ui.ColorAction
import com.notrch.app.ui.PinAction
import com.notrch.app.ui.TrashActions
import com.notrch.app.ui.backgroundColor
import com.notrch.app.ui.theme.glass
import com.notrch.app.ui.theme.glassBackground

@Composable
fun EditorScreen(
    onDraw: (String) -> Unit,
    model: NotesViewModel,
    images: List<NoteImage>,
    lastRemoved: NoteImage?,
    initial: Note,
    labels: List<Label>,
    initialLabels: Set<String>,
    onCreateLabel: (String) -> Label?,
    onEdit: (Note, Set<String>) -> Unit,
    onBack: () -> Unit,
    onMove: (Move) -> Unit,
    onDelete: () -> Unit,
) {
    var draft by remember(initial.id) { mutableStateOf(initial) }
    val hasContent = !draft.isBlank() || images.isNotEmpty() || lastRemoved != null
    val keyboard = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    var confirmTrash by rememberSaveable { mutableStateOf(false) }
    var removed by remember { mutableStateOf<NoteImage?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val removedText = stringResource(R.string.image_removed)
    val undo = stringResource(R.string.undo)
    LaunchedEffect(removed) {
        val image = removed ?: return@LaunchedEffect
        val result = snackbar.showSnackbar(removedText, undo, duration = SnackbarDuration.Long)
        if (result == SnackbarResult.ActionPerformed) model.setRemoved(image, false)
        removed = null
    }
    if (confirmTrash) {
        AlertDialog(
            onDismissRequest = { confirmTrash = false },
            title = { Text(stringResource(R.string.last_image_question)) },
            text = { Text(stringResource(R.string.last_image_info)) },
            confirmButton = {
                TextButton(onClick = { confirmTrash = false; onMove(Move.TRASH) }) {
                    Text(stringResource(R.string.to_trash))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmTrash = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
    var labelIds by rememberSaveable(initial.id) { mutableStateOf(initialLabels.toList()) }
    fun edit(note: Note) {
        draft = note
        onEdit(note, labelIds.toSet())
    }

    val background = if (draft.color == NoteColor.DEFAULT) Modifier.glassBackground()
        else Modifier.background(draft.color.backgroundColor())
    Column(background.safeDrawingPadding().padding(horizontal = 8.dp)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp).glass().padding(horizontal = 4.dp)) {
            IconButton(onClick = onBack) {
                Icon(painterResource(R.drawable.back), stringResource(R.string.back))
            }
            Spacer(Modifier.weight(1f))
            if (draft.trashed) {
                TrashActions(onMove, onDelete)
            } else {
                if (!draft.archived) PinAction(draft.pinned) { edit(draft.copy(pinned = !draft.pinned)) }
                if (hasContent) ArchiveAction(draft.archived, onMove)
            }
        }
        if (!keyboard) {
            if (draft.isBlank() && images.isEmpty() && lastRemoved != null) {
                if (draft.trashed) {
                    Text(stringResource(R.string.removed_images), Modifier.padding(12.dp))
                } else {
                    TextButton(onClick = { model.setRemoved(lastRemoved, false) }) {
                        Text(stringResource(R.string.restore_image))
                    }
                }
            }
            ImageGallery(images, draft.trashed, onDraw) { image ->
                if (images.size == 1 && draft.isBlank()) {
                    confirmTrash = true
                } else {
                    model.setRemoved(image, true)
                    removed = image
                }
            }
        }
        val colors = TextFieldDefaults.colors(
            focusedContainerColor = Color.Transparent,
            unfocusedContainerColor = Color.Transparent,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
        )
        TextField(
            value = draft.title,
            readOnly = draft.trashed,
            onValueChange = { edit(draft.copy(title = it)) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(stringResource(R.string.title)) },
            textStyle = MaterialTheme.typography.headlineSmall,
            singleLine = true,
            colors = colors,
        )
        val items = draft.checklist
        if (items == null) {
            TextField(
                value = draft.body,
                readOnly = draft.trashed,
                onValueChange = { edit(draft.copy(body = it)) },
                modifier = Modifier.fillMaxWidth().weight(1f),
                placeholder = { Text(stringResource(R.string.body)) },
                textStyle = MaterialTheme.typography.bodyLarge,
                colors = colors,
            )
        } else {
            ChecklistEditor(
                items = items,
                readOnly = draft.trashed,
                modifier = Modifier.fillMaxWidth().weight(1f),
                onChange = { edit(draft.copy(checklist = it)) },
            )
        }
        SnackbarHost(snackbar)
        LabelChips(
            labels.filter { it.id in labelIds },
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 6.dp),
        )
        if (!draft.trashed) {
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp).glass().padding(horizontal = 4.dp)) {
                ColorAction(draft.color) { edit(draft.copy(color = it)) }
                ImagePicker(model, draft, labelIds.toSet())
                LabelAction(labels, listOf(labelIds.toSet()), onCreateLabel) { add, remove ->
                    labelIds = (labelIds.toSet() + add - remove).toList()
                    edit(draft)
                }
                if (items == null) {
                    ActionIcon(R.drawable.checklist, R.string.make_checklist) {
                        edit(draft.copy(body = "", checklist = draft.body.lines().map { ChecklistItem(it) }))
                    }
                } else {
                    ConvertToTextAction(items) {
                        edit(draft.copy(body = items.joinToString("\n") { it.text }, checklist = null))
                    }
                }
                Spacer(Modifier.weight(1f))
                if (hasContent) {
                    ActionIcon(R.drawable.trash, R.string.to_trash) { onMove(Move.TRASH) }
                }
            }
        }
    }
}
