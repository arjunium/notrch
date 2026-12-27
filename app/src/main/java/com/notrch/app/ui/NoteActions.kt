package com.notrch.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.notrch.app.Move
import com.notrch.app.R
import com.notrch.app.data.NoteColor
import com.notrch.app.ui.theme.pressBounce

private data class Swatch(val name: Int, val light: Color, val dark: Color)

private val palette = mapOf(
    NoteColor.ROSE to Swatch(R.string.rose, Color(0xFFFFDFE2), Color(0xFF552F39)),
    NoteColor.PEACH to Swatch(R.string.peach, Color(0xFFFFE2CA), Color(0xFF543728)),
    NoteColor.HONEY to Swatch(R.string.honey, Color(0xFFFFF0BF), Color(0xFF4B4020)),
    NoteColor.MINT to Swatch(R.string.mint, Color(0xFFD3F3E4), Color(0xFF1A483D)),
    NoteColor.SKY to Swatch(R.string.sky, Color(0xFFD9EBFF), Color(0xFF243F58)),
    NoteColor.LILAC to Swatch(R.string.lilac, Color(0xFFECE1FF), Color(0xFF403456)),
)

@Composable
fun NoteColor.backgroundColor(): Color {
    val swatch = palette[this] ?: return MaterialTheme.colorScheme.surface
    return if (isSystemInDarkTheme()) swatch.dark else swatch.light
}

@Composable
fun ActionIcon(icon: Int, label: Int, onClick: () -> Unit) {
    val interactions = remember { MutableInteractionSource() }
    IconButton(onClick = onClick, interactionSource = interactions, modifier = Modifier.pressBounce(interactions)) {
        Icon(painterResource(icon), stringResource(label))
    }
}

@Composable
fun PinAction(pinned: Boolean, onClick: () -> Unit) {
    ActionIcon(
        if (pinned) R.drawable.pinned else R.drawable.pin,
        if (pinned) R.string.unpin else R.string.pin,
        onClick,
    )
}

@Composable
fun ArchiveAction(archived: Boolean, onMove: (Move) -> Unit) {
    if (archived) {
        ActionIcon(R.drawable.unarchive, R.string.unarchive) { onMove(Move.UNARCHIVE) }
    } else {
        ActionIcon(R.drawable.archive, R.string.archive) { onMove(Move.ARCHIVE) }
    }
}

@Composable
fun TrashActions(onMove: (Move) -> Unit, onDelete: () -> Unit) {
    var confirming by rememberSaveable { mutableStateOf(false) }
    ActionIcon(R.drawable.restore, R.string.restore) { onMove(Move.RESTORE) }
    ActionIcon(R.drawable.trash, R.string.delete) { confirming = true }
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

@Composable
fun ColorAction(current: NoteColor?, onColor: (NoteColor) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    ActionIcon(R.drawable.palette, R.string.note_color) { open = true }
    if (!open) return
    AlertDialog(
        onDismissRequest = { open = false },
        title = { Text(stringResource(R.string.note_color)) },
        text = {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                NoteColor.entries.forEach { color ->
                    val label = stringResource(palette[color]?.name ?: R.string.default_color)
                    Box(
                        Modifier.size(48.dp).clip(CircleShape)
                            .background(color.backgroundColor())
                            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                            .semantics { contentDescription = label }
                            .selectable(current == color, role = Role.RadioButton) {
                                open = false
                                onColor(color)
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (current == color) Icon(painterResource(R.drawable.check), null)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { open = false }) { Text(stringResource(R.string.cancel)) }
        },
    )
}
