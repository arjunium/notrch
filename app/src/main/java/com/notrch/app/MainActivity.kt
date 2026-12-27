package com.notrch.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.navigation.NavType
import com.notrch.app.data.Note
import com.notrch.app.ui.editor.EditorScreen
import com.notrch.app.ui.home.HomeScreen
import com.notrch.app.ui.theme.NotrchTheme
import java.util.UUID

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            NotrchTheme {
                NotesApp()
            }
        }
    }
}

@Composable
private fun NotesApp(model: NotesViewModel = viewModel()) {
    val state by model.state.collectAsStateWithLifecycle()
    val nav = rememberNavController()
    Surface(modifier = Modifier.fillMaxSize()) {
        Column(Modifier.safeDrawingPadding().imePadding()) {
            if (state.storageError) {
                TextButton(onClick = model::retry) {
                    Text(stringResource(R.string.storage_error))
                }
            }
            val notes = state.notes ?: return@Column
            NavHost(navController = nav, startDestination = "home") {
                composable("home") {
                    val isList by model.isList.collectAsStateWithLifecycle()
                    HomeScreen(
                        model = model,
                        state = state,
                        isList = isList,
                        onToggleLayout = model::toggleLayout,
                        onNew = { label ->
                            val suffix = label?.let { "?label=$it" }.orEmpty()
                            nav.navigate("editor/${UUID.randomUUID()}$suffix")
                        },
                        onOpen = { nav.navigate("editor/$it") },
                    )
                }
                composable(
                    "editor/{id}?label={label}",
                    arguments = listOf(navArgument("label") { type = NavType.StringType; nullable = true }),
                ) { entry ->
                    val id = requireNotNull(entry.arguments?.getString("id"))
                    val note = notes.find { it.id == id }
                    val defaultLabel = entry.arguments?.getString("label")
                    EditorScreen(
                        initial = note ?: Note(id),
                        labels = state.labels,
                        initialLabels = if (note == null) setOfNotNull(defaultLabel) else state.assignments[id].orEmpty(),
                        onCreateLabel = { model.saveLabel(null, it) },
                        onEdit = model::edit,
                        onBack = { nav.popBackStack() },
                        onMove = {
                            model.move(setOf(id), it)
                            nav.popBackStack()
                        },
                        onDelete = {
                            model.deleteForever(setOf(id))
                            nav.popBackStack()
                        },
                    )
                }
            }
        }
    }
}
