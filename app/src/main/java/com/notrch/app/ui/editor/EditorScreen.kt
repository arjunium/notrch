package com.notrch.app.ui.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.notrch.app.R
import com.notrch.app.data.Note

@Composable
fun EditorScreen(initial: Note, onEdit: (Note) -> Unit, onBack: () -> Unit, onDelete: () -> Unit) {
    var draft by remember(initial.id) { mutableStateOf(initial) }
    var confirming by rememberSaveable { mutableStateOf(false) }
    fun edit(note: Note) {
        draft = note
        onEdit(note)
    }

    Column(Modifier.padding(horizontal = 8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            IconButton(onClick = onBack) {
                Icon(painterResource(R.drawable.back), stringResource(R.string.back))
            }
            if (!draft.isBlank()) {
                TextButton(onClick = { confirming = true }) {
                    Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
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
            onValueChange = { edit(draft.copy(title = it)) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(stringResource(R.string.title)) },
            textStyle = MaterialTheme.typography.headlineSmall,
            singleLine = true,
            colors = colors,
        )
        TextField(
            value = draft.body,
            onValueChange = { edit(draft.copy(body = it)) },
            modifier = Modifier.fillMaxWidth().weight(1f),
            placeholder = { Text(stringResource(R.string.body)) },
            textStyle = MaterialTheme.typography.bodyLarge,
            colors = colors,
        )
    }
    if (confirming) {
        AlertDialog(
            onDismissRequest = { confirming = false },
            title = { Text(stringResource(R.string.delete_question)) },
            text = { Text(stringResource(R.string.delete_warning)) },
            confirmButton = {
                TextButton(onClick = { confirming = false; onDelete() }) {
                    Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirming = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}
