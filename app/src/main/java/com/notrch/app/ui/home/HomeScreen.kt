package com.notrch.app.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ripple
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.notrch.app.Move
import com.notrch.app.NotesViewModel
import com.notrch.app.R
import com.notrch.app.data.Note
import com.notrch.app.data.NoteImage
import com.notrch.app.ui.images.ImagePreview
import com.notrch.app.data.Label
import com.notrch.app.data.NotesState
import com.notrch.app.ui.LabelAction
import com.notrch.app.ui.LabelChips
import com.notrch.app.ui.ManageLabels
import com.notrch.app.data.ChecklistItem
import com.notrch.app.data.NoteColor
import com.notrch.app.ui.ActionIcon
import com.notrch.app.ui.ArchiveAction
import com.notrch.app.ui.ColorAction
import com.notrch.app.ui.PinAction
import com.notrch.app.ui.TrashActions
import com.notrch.app.ui.backgroundColor
import com.notrch.app.ui.theme.glass
import com.notrch.app.ui.theme.glassBackground
import com.notrch.app.ui.theme.pressBounce
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

private enum class Folder(val label: Int, val icon: Int) {
    NOTES(R.string.notes, R.drawable.note),
    ARCHIVE(R.string.archive, R.drawable.archive),
    TRASH(R.string.trash, R.drawable.trash);

    fun includes(note: Note) = when (this) {
        NOTES -> !note.trashed && !note.archived
        ARCHIVE -> !note.trashed && note.archived
        TRASH -> note.trashed
    }
}

@Composable
fun HomeScreen(
    model: NotesViewModel,
    state: NotesState,
    isList: Boolean,
    onToggleLayout: () -> Unit,
    onNew: (String?) -> Unit,
    onDraw: (String?) -> Unit,
    onOpen: (String) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var folder by rememberSaveable { mutableStateOf(Folder.NOTES) }
    var selection by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var labelId by rememberSaveable { mutableStateOf<String?>(null) }
    var managing by rememberSaveable { mutableStateOf(false) }
    val activeLabel = state.labels.find { it.id == labelId }
    val results = remember(state, query, folder, activeLabel) {
        val term = query.trim()
        state.notes.orEmpty().filter { note ->
            folder.includes(note) &&
                (activeLabel == null || activeLabel.id in state.assignments[note.id].orEmpty()) &&
                (term.isEmpty() ||
                note.title.contains(term, ignoreCase = true) || note.body.contains(term, ignoreCase = true) ||
                note.checklist.orEmpty().any { it.text.contains(term, ignoreCase = true) })
        }
    }
    val selected = results.filter { it.id in selection }
    var drag by remember { mutableStateOf<NoteDrag?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    LaunchedEffect(model, resources) {
        model.moves.collectLatest { receipt ->
            val result = snackbar.showSnackbar(
                resources.getString(receipt.move.message),
                actionLabel = resources.getString(R.string.undo),
                duration = SnackbarDuration.Long,
            )
            if (result == SnackbarResult.ActionPerformed) model.undo(receipt)
        }
    }
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    fun clearSearch() {
        query = ""
        focus.clearFocus()
    }
    fun toggle(id: String) {
        focus.clearFocus()
        snackbar.currentSnackbarData?.dismiss()
        selection = if (id in selection) selection - id else selection + id
    }
    BackHandler(drawer.isClosed && (selected.isNotEmpty() || query.isNotEmpty() || folder != Folder.NOTES || activeLabel != null)) {
        when {
            selected.isNotEmpty() -> selection = emptyList()
            query.isNotEmpty() -> clearSearch()
            activeLabel != null -> labelId = null
            else -> folder = Folder.NOTES
        }
    }
    if (managing) {
        ManageLabels(state.labels, model::saveLabel, model::deleteLabel) { managing = false }
    }

    ModalNavigationDrawer(
        drawerState = drawer,
        scrimColor = Color.Black.copy(alpha = 0.27f),
        gesturesEnabled = selected.isEmpty() && drag == null,
        drawerContent = {
            NotesDrawer(
                folder = folder,
                labels = state.labels,
                activeLabel = activeLabel,
                onManage = { managing = true },
                onFolder = { next, label ->
                    folder = next
                    labelId = label?.id
                    clearSearch()
                    scope.launch { drawer.close() }
                },
                onNew = {
                    folder = Folder.NOTES
                    clearSearch()
                    scope.launch { drawer.close(); onNew(activeLabel?.id) }
                },
            )
        },
    ) {
        val behindDrawer = drawer.isOpen || drawer.targetValue == DrawerValue.Open
        Box(
            Modifier.fillMaxSize()
                .then(if (behindDrawer) Modifier.blur(16.dp) else Modifier)
                .glassBackground().safeDrawingPadding(),
        ) {
            Column {
                if (selected.isNotEmpty()) {
                    SelectionBar(selected, folder, model, state) { selection = emptyList() }
                } else Box(if (drag != null) Modifier.blur(8.dp) else Modifier) {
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
                }
                if (folder != Folder.NOTES) SectionTitle(folder.label)
                if (activeLabel != null) {
                    Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(painterResource(R.drawable.label), null)
                        Text(
                            activeLabel.name, Modifier.weight(1f).padding(start = 8.dp),
                            style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        IconButton(onClick = { labelId = null }) {
                            Icon(painterResource(R.drawable.add), stringResource(R.string.clear_label), Modifier.rotate(45f))
                        }
                    }
                }
                if (results.isEmpty()) {
                    EmptyNotes(
                        when {
                            query.isNotBlank() -> EmptyState.SEARCH
                            activeLabel != null -> EmptyState.LABEL
                            folder == Folder.ARCHIVE -> EmptyState.ARCHIVE
                            folder == Folder.TRASH -> EmptyState.TRASH
                            else -> EmptyState.NOTES
                        },
                    )
                } else {
                    NotesGrid(
                        notes = results,
                        state = state,
                        isList = isList,
                        showPins = folder == Folder.NOTES,
                        selection = selection,
                        drag = drag,
                        onDrag = { drag = it },
                        onDrop = { from, to -> model.reorder(results, from, to) },
                        onClick = { if (selected.isEmpty()) onOpen(it) else toggle(it) },
                        onLongClick = ::toggle,
                    )
                }
            }
            val showCreate = remember { MutableTransitionState(false) }
            showCreate.targetState = folder == Folder.NOTES && selected.isEmpty()
            AnimatedVisibility(
                visibleState = showCreate,
                modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp)
                    .then(if (drag != null) Modifier.blur(8.dp) else Modifier),
                enter = scaleIn(spring(dampingRatio = 0.38f, stiffness = 540f), initialScale = 0.38f),
                exit = scaleOut(tween(120), targetScale = 0.7f) + fadeOut(tween(120)),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    NewNoteButton(R.drawable.edit, R.string.new_drawing) { clearSearch(); onDraw(activeLabel?.id) }
                    NewNoteButton(R.drawable.add, R.string.new_note) { clearSearch(); onNew(activeLabel?.id) }
                }
            }
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 88.dp))
        }
    }
}

@Composable
private fun NewNoteButton(icon: Int, label: Int, onClick: () -> Unit) {
    val interactions = remember { MutableInteractionSource() }
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier.size(56.dp)
            .pressBounce(interactions, 0.75f)
            .glass(RoundedCornerShape(18.dp), colors.primaryContainer.copy(alpha = 0.66f))
            .clickable(interactions, ripple(), role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon), stringResource(label), tint = colors.onPrimaryContainer)
    }
}

private enum class EmptyState(val icon: Int, val title: Int, val hint: Int) {
    NOTES(R.drawable.note, R.string.empty_notes, R.string.empty_notes_hint),
    ARCHIVE(R.drawable.archive, R.string.empty_archive, R.string.empty_archive_hint),
    TRASH(R.drawable.trash, R.string.empty_trash, R.string.empty_trash_hint),
    LABEL(R.drawable.label, R.string.empty_label, R.string.empty_label_hint),
    SEARCH(R.drawable.search, R.string.no_matches, R.string.search_hint),
}

@Composable
private fun EmptyNotes(state: EmptyState) {
    Crossfade(state, animationSpec = tween(170), label = "Empty notes") { empty ->
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(start = 28.dp, end = 28.dp, top = 12.dp, bottom = 88.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
        ) {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer) {
                Icon(painterResource(empty.icon), null, Modifier.padding(20.dp).size(36.dp))
            }
            Text(
                stringResource(empty.title),
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
            )
            Text(
                stringResource(empty.hint),
                modifier = Modifier.widthIn(max = 280.dp),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun NotesDrawer(
    folder: Folder,
    labels: List<Label>,
    activeLabel: Label?,
    onManage: () -> Unit,
    onFolder: (Folder, Label?) -> Unit,
    onNew: () -> Unit,
) {
    val dark = isSystemInDarkTheme()
    val shape = RoundedCornerShape(26.dp)
    val colors = MaterialTheme.colorScheme
    ModalDrawerSheet(
        modifier = Modifier.widthIn(max = 360.dp).fillMaxWidth(0.86f)
            // Inset the panel itself so its glass edge never crosses the system bars.
            .safeDrawingPadding()
            .padding(start = 8.dp, top = 8.dp, bottom = 8.dp)
            .glass(shape, colors.surface.copy(alpha = if (android.os.Build.VERSION.SDK_INT >= 31) 0.72f else 0.94f)),
        windowInsets = WindowInsets(0),
        drawerShape = shape,
        drawerContainerColor = Color.Transparent,
        drawerContentColor = colors.onSurface,
    ) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Image(
                painterResource(if (dark) R.drawable.wordmark_mono else R.drawable.wordmark),
                contentDescription = stringResource(R.string.app_name),
                modifier = Modifier.padding(start = 26.dp, top = 28.dp, bottom = 28.dp).width(136.dp),
            )
            Folder.entries.forEach { item ->
                DrawerEntry(
                    name = stringResource(item.label),
                    icon = item.icon,
                    selected = folder == item && activeLabel == null,
                    onClick = { onFolder(item, null) },
                )
            }
            DrawerEntry(stringResource(R.string.new_note), R.drawable.add, onClick = onNew)
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 26.dp, vertical = 12.dp),
                color = colors.onSurface.copy(alpha = 0.13f),
            )
            DrawerEntry(stringResource(R.string.manage_labels), R.drawable.edit, onClick = onManage)
            labels.forEach { label ->
                DrawerEntry(
                    name = label.name,
                    icon = R.drawable.label,
                    selected = activeLabel == label,
                    onClick = { onFolder(Folder.NOTES, label) },
                )
            }
        }
    }
}

@Composable
private fun DrawerEntry(name: String, icon: Int, selected: Boolean = false, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val interactions = remember { MutableInteractionSource() }
    NavigationDrawerItem(
        interactionSource = interactions,
        label = { Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        badge = { Icon(painterResource(icon), null, tint = if (selected) colors.primary else colors.onSurfaceVariant) },
        selected = selected,
        onClick = onClick,
        modifier = Modifier.padding(horizontal = 12.dp)
            .pressBounce(interactions, 0.925f)
            .then(if (selected) Modifier.glass(tint = colors.primary.copy(0.12f)) else Modifier),
        colors = NavigationDrawerItemDefaults.colors(
            selectedContainerColor = Color.Transparent,
            unselectedContainerColor = Color.Transparent,
            selectedTextColor = colors.onSurface,
        ),
    )
}

@Composable
private fun SelectionBar(notes: List<Note>, folder: Folder, model: NotesViewModel, state: NotesState, close: () -> Unit) {
    val ids = notes.mapTo(mutableSetOf()) { it.id }
    fun move(action: Move) {
        model.move(ids, action)
        close()
    }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 12.dp).glass().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ActionIcon(R.drawable.back, R.string.cancel, close)
        Text(stringResource(R.string.selected_count, notes.size), Modifier.weight(1f), maxLines = 1)
        if (folder == Folder.TRASH) {
            TrashActions(::move) { model.deleteForever(ids); close() }
        } else {
            if (folder == Folder.NOTES) {
                val allPinned = notes.all { it.pinned }
                PinAction(allPinned) { model.pin(ids, !allPinned); close() }
            }
            ColorAction(notes.map { it.color }.distinct().singleOrNull()) {
                model.color(ids, it)
                close()
            }
            LabelAction(
                state.labels, ids.map { state.assignments[it].orEmpty() }, { model.saveLabel(null, it) },
            ) { add, remove ->
                model.assignLabels(ids, add, remove)
                close()
            }
            ArchiveAction(folder == Folder.ARCHIVE, ::move)
            ActionIcon(R.drawable.trash, R.string.to_trash) { move(Move.TRASH) }
        }
    }
}

@Composable
private fun SectionTitle(label: Int) {
    Text(
        stringResource(label),
        Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun NotesGrid(
    notes: List<Note>,
    state: NotesState,
    isList: Boolean,
    showPins: Boolean,
    selection: List<String>,
    drag: NoteDrag?,
    onDrag: (NoteDrag?) -> Unit,
    onDrop: (String, String) -> Unit,
    onClick: (String) -> Unit,
    onLongClick: (String) -> Unit,
) {
    val (pinned, others) = remember(notes, showPins) { notes.partition { showPins && it.pinned } }
    val grid = rememberLazyStaggeredGridState()
    val arrange = showPins && selection.isEmpty()
    val gesture = if (arrange) Modifier.arrangeCards(grid, notes, drag, onDrag, onLongClick, onDrop) else Modifier
    Box(Modifier.fillMaxSize().padding(horizontal = 12.dp).padding(top = 4.dp).then(gesture)) {
        LazyVerticalStaggeredGrid(
            state = grid,
            modifier = if (drag == null) Modifier else Modifier.blur(6.dp).alpha(.62f),
            columns = StaggeredGridCells.Fixed(if (isList) 1 else 2),
            contentPadding = PaddingValues(bottom = 100.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalItemSpacing = 8.dp,
        ) {
            for (group in listOf(pinned, others)) {
                if (group.isEmpty()) continue
                if (pinned.isNotEmpty()) {
                    item(span = StaggeredGridItemSpan.FullLine) {
                        SectionTitle(if (group === pinned) R.string.pinned else R.string.others)
                    }
                }
                items(group, key = { it.id }) { note ->
                    val assigned = state.assignments[note.id].orEmpty()
                    NoteCard(
                        note, state.labels.filter { it.id in assigned }, note.id in selection,
                        images = state.visibleImages(note.id),
                        onClick = { onClick(note.id) },
                        onLongClick = { onLongClick(note.id) },
                        arrange = arrange,
                        modifier = Modifier.animateItem(placementSpec = spring(dampingRatio = 0.51f, stiffness = 560f))
                            .alpha(if (drag?.note?.id == note.id) 0f else 1f),
                    )
                }
            }
        }
        if (drag != null) DragPreview(drag, state, grid.cardAt(drag.pointer))
    }
}

@Composable
private fun DragPreview(
    drag: NoteDrag,
    state: NotesState,
    target: androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridItemInfo?,
) {
        val density = LocalDensity.current
        val note = drag.note
        val shape = RoundedCornerShape(12.dp)
        if (target != null && target.key != note.id && state.notes.orEmpty().any { it.id == target.key && it.pinned == note.pinned }) {
            Box(Modifier.offset { target.offset }
                .size(with(density) { target.size.width.toDp() }, with(density) { target.size.height.toDp() })
                .border(2.dp, MaterialTheme.colorScheme.primary, shape))
        }
        val assigned = state.assignments[note.id].orEmpty()
        NoteCard(
            note, state.labels.filter { it.id in assigned }, false, state.visibleImages(note.id), {}, {},
            modifier = Modifier.offset { drag.origin }.width(with(density) { drag.size.width.toDp() })
                .graphicsLayer {
                    translationX = drag.pointer.x - drag.start.x
                    translationY = drag.pointer.y - drag.start.y - 8.dp.toPx()
                    scaleX = 1.04f
                    scaleY = 1.04f
                }.shadow(14.dp, shape).background(MaterialTheme.colorScheme.surface, shape)
                .clearAndSetSemantics {},
        )
}

@Composable
private fun NoteCard(
    note: Note,
    labels: List<Label>,
    chosen: Boolean,
    images: List<NoteImage>,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    arrange: Boolean = false,
) {
    val shape = RoundedCornerShape(12.dp)
    val interactions = remember { MutableInteractionSource() }
    val tint = if (note.color == NoteColor.DEFAULT) Color.Transparent else note.color.backgroundColor().copy(0.79f)
    Surface(
        modifier = modifier.fillMaxWidth().pressBounce(interactions, 0.92f).glass(shape, tint),
        shape = shape,
        color = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = when {
            chosen -> BorderStroke(3.dp, MaterialTheme.colorScheme.primary)
            else -> null
        },
    ) {
        Column(
            Modifier.semantics {
                selected = chosen
                if (arrange) onLongClick { onLongClick(); true }
            }.combinedClickable(
                    interactionSource = interactions, indication = ripple(),
                    onClick = onClick, onLongClick = if (arrange) null else onLongClick,
                )
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ImagePreview(images)
            if (images.isEmpty() && note.isBlank()) {
                Text(stringResource(R.string.removed_images), style = MaterialTheme.typography.bodyMedium)
            }
            if (note.title.isNotBlank()) {
                Text(
                    note.title.trim(),
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (note.checklist != null) {
                ChecklistPreview(note.checklist)
            } else if (note.body.isNotBlank()) {
                Text(
                    note.body.trim(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 6,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            LabelChips(labels)
        }
    }
}

@Composable
private fun ChecklistPreview(items: List<ChecklistItem>) {
    val visible = items.filter { it.text.isNotBlank() }
    visible.take(4).forEach { item ->
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(
                painterResource(if (item.checked) R.drawable.checked_box else R.drawable.empty_box),
                stringResource(if (item.checked) R.string.checked else R.string.unchecked),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                item.text,
                style = MaterialTheme.typography.bodyMedium,
                textDecoration = if (item.checked) TextDecoration.LineThrough else TextDecoration.None,
                color = if (item.checked) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
    if (visible.size > 4) {
        Text(stringResource(R.string.more_items, visible.size - 4), style = MaterialTheme.typography.labelSmall)
    }
}
