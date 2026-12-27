package com.notrch.app.ui.editor

import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.notrch.app.R
import com.notrch.app.data.ChecklistItem
import com.notrch.app.ui.ActionIcon

@Composable
fun ChecklistEditor(
    items: List<ChecklistItem>,
    readOnly: Boolean,
    modifier: Modifier,
    onChange: (List<ChecklistItem>) -> Unit,
) {
    val list = rememberLazyListState()
    val focus = LocalFocusManager.current
    var pendingFocus by remember { mutableStateOf<String?>(null) }
    fun insert(index: Int) {
        val item = ChecklistItem()
        onChange(items.toMutableList().apply { add(index, item) })
        pendingFocus = item.id
    }
    LaunchedEffect(pendingFocus) {
        val index = items.indexOfFirst { it.id == pendingFocus }
        if (index >= 0) list.scrollToItem(index)
    }
    LazyColumn(modifier, state = list) {
        itemsIndexed(items, key = { _, item -> item.id }) { index, item ->
            val requester = remember { FocusRequester() }
            if (pendingFocus == item.id) {
                LaunchedEffect(item.id) {
                    requester.requestFocus()
                    pendingFocus = null
                }
            }
            Row(
                Modifier.fillMaxWidth().animateItem(placementSpec = spring(dampingRatio = 0.46f, stiffness = 600f)),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                fun replace(updated: ChecklistItem) {
                    onChange(items.toMutableList().apply { set(index, updated) })
                }
                val label = item.text.ifBlank { stringResource(R.string.list_item) }
                Checkbox(
                    checked = item.checked,
                    onCheckedChange = { replace(item.copy(checked = it)) },
                    enabled = !readOnly,
                    modifier = Modifier.semantics { contentDescription = label },
                )
                ItemText(
                    item = item,
                    readOnly = readOnly,
                    modifier = Modifier.weight(1f).focusRequester(requester),
                    onText = { replace(item.copy(text = it)) },
                    onNext = { insert(index + 1) },
                )
                if (!readOnly) {
                    fun move(to: Int) {
                        focus.clearFocus()
                        onChange(items.toMutableList().apply { add(to, removeAt(index)) })
                    }
                    MoveButton(up = true, enabled = index > 0) { move(index - 1) }
                    MoveButton(up = false, enabled = index < items.lastIndex) { move(index + 1) }
                    IconButton(onClick = {
                        focus.clearFocus()
                        onChange(items.filterNot { it.id == item.id })
                    }) {
                        Icon(painterResource(R.drawable.add), stringResource(R.string.remove_item), Modifier.rotate(45f))
                    }
                }
            }
        }
        if (!readOnly) {
            item {
                TextButton(onClick = { insert(items.size) }) {
                    Icon(painterResource(R.drawable.add), null)
                    Text(stringResource(R.string.add_item), Modifier.padding(start = 8.dp))
                }
            }
        }
    }
}

@Composable
private fun ItemText(
    item: ChecklistItem,
    readOnly: Boolean,
    modifier: Modifier,
    onText: (String) -> Unit,
    onNext: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    BasicTextField(
        value = item.text,
        onValueChange = onText,
        modifier = modifier,
        readOnly = readOnly,
        textStyle = MaterialTheme.typography.bodyLarge.copy(
            color = if (item.checked) colors.onSurfaceVariant else colors.onSurface,
            textDecoration = if (item.checked) TextDecoration.LineThrough else TextDecoration.None,
        ),
        cursorBrush = SolidColor(colors.primary),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
        keyboardActions = KeyboardActions(onNext = { if (!readOnly) onNext() }),
        decorationBox = { field ->
            Box(Modifier.heightIn(min = 48.dp).padding(vertical = 8.dp), contentAlignment = Alignment.CenterStart) {
                if (item.text.isEmpty()) Text(stringResource(R.string.list_item), color = colors.onSurfaceVariant)
                field()
            }
        },
    )
}

@Composable
private fun MoveButton(up: Boolean, enabled: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = enabled) {
        Icon(
            painterResource(R.drawable.chevron),
            stringResource(if (up) R.string.move_up else R.string.move_down),
            Modifier.rotate(if (up) 0f else 180f),
        )
    }
}

@Composable
fun ConvertToTextAction(items: List<ChecklistItem>, onConvert: () -> Unit) {
    var confirming by rememberSaveable { mutableStateOf(false) }
    ActionIcon(R.drawable.text_note, R.string.make_text) {
        if (items.any { it.checked }) confirming = true else onConvert()
    }
    if (confirming) {
        AlertDialog(
            onDismissRequest = { confirming = false },
            title = { Text(stringResource(R.string.remove_checks)) },
            text = { Text(stringResource(R.string.remove_checks_info)) },
            confirmButton = {
                TextButton(onClick = { confirming = false; onConvert() }) {
                    Text(stringResource(R.string.make_text))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirming = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}
