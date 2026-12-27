package com.notrch.app.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.notrch.app.R
import com.notrch.app.data.Note
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    notes: List<Note>,
    isList: Boolean,
    onToggleLayout: () -> Unit,
    onNew: () -> Unit,
    onOpen: (String) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val results = remember(notes, query) {
        val term = query.trim()
        if (term.isEmpty()) notes else notes.filter {
            it.title.contains(term, ignoreCase = true) || it.body.contains(term, ignoreCase = true)
        }
    }
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    fun clearSearch() {
        query = ""
        focus.clearFocus()
    }
    BackHandler(query.isNotEmpty() && drawer.isClosed) { clearSearch() }

    ModalNavigationDrawer(
        drawerState = drawer,
        drawerContent = {
            NotesDrawer(
                onNotes = {
                    clearSearch()
                    scope.launch { drawer.close() }
                },
                onNew = {
                    clearSearch()
                    scope.launch { drawer.close(); onNew() }
                },
            )
        },
    ) {
        Box(Modifier.fillMaxSize()) {
            Column {
                NotesSearchBar(
                    query = query,
                    onQuery = { query = it },
                    isList = isList,
                    onToggleLayout = onToggleLayout,
                    onMenu = {
                        focus.clearFocus()
                        scope.launch { drawer.open() }
                    },
                )
                if (results.isEmpty() && query.isNotBlank()) {
                    Text(
                        stringResource(R.string.no_matches),
                        modifier = Modifier.align(Alignment.CenterHorizontally).padding(24.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    NotesGrid(results, isList, onOpen)
                }
            }
            FloatingActionButton(
                onClick = { clearSearch(); onNew() },
                modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp),
            ) {
                Icon(painterResource(R.drawable.add), stringResource(R.string.new_note))
            }
        }
    }
}

@Composable
private fun NotesDrawer(onNotes: () -> Unit, onNew: () -> Unit) {
    ModalDrawerSheet {
        Text(
            stringResource(R.string.app_name),
            modifier = Modifier.padding(24.dp),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        NavigationDrawerItem(
            label = { Text(stringResource(R.string.notes)) },
            selected = true,
            onClick = onNotes,
            modifier = Modifier.padding(horizontal = 12.dp),
        )
        NavigationDrawerItem(
            label = { Text(stringResource(R.string.new_note)) },
            selected = false,
            onClick = onNew,
            modifier = Modifier.padding(horizontal = 12.dp),
        )
    }
}

@Composable
private fun NotesGrid(notes: List<Note>, isList: Boolean, onOpen: (String) -> Unit) {
    LazyVerticalStaggeredGrid(
        columns = StaggeredGridCells.Fixed(if (isList) 1 else 2),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 100.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalItemSpacing = 8.dp,
    ) {
        items(notes, key = { it.id }) { note ->
            NoteCard(note, onClick = { onOpen(note.id) })
        }
    }
}

@Composable
private fun NoteCard(note: Note, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (note.title.isNotBlank()) {
                Text(
                    note.title.trim(),
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (note.body.isNotBlank()) {
                Text(
                    note.body.trim(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 6,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
