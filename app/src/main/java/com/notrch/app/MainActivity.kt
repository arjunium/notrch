package com.notrch.app

import android.os.Bundle
import com.notrch.app.ui.drawing.Whiteboard
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.animation.scaleIn
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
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
        enableEdgeToEdge()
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
        Column {
            if (state.storageError) {
                TextButton(onClick = model::retry, modifier = Modifier.safeDrawingPadding()) {
                    Text(stringResource(R.string.storage_error))
                }
            }
            val notes = state.notes ?: return@Column
            NavHost(
                navController = nav,
                startDestination = "home",
                enterTransition = {
                    fadeIn(tween(145)) +
                        slideInVertically(spring(dampingRatio = 0.49f, stiffness = 620f)) { it / 10 }
                },
                exitTransition = { fadeOut(tween(120)) },
                popEnterTransition = {
                    fadeIn(tween(150)) + scaleIn(spring(dampingRatio = 0.41f, stiffness = 620f), initialScale = 0.91f)
                },
                popExitTransition = { fadeOut(tween(140)) + slideOutVertically(tween(180)) { it / 14 } },
            ) {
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
                        onDraw = { label ->
                            val suffix = label?.let { "?label=$it" }.orEmpty()
                            nav.navigate("board/${UUID.randomUUID()}$suffix")
                        },
                    )
                }
                composable(
                    "board/{id}?label={label}&image={image}",
                    arguments = listOf(
                        navArgument("label") { type = NavType.StringType; nullable = true },
                        navArgument("image") { type = NavType.StringType; nullable = true },
                    ),
                ) {
                    Whiteboard(viewModel()) { nav.popBackStack() }
                }
                composable(
                    "editor/{id}?label={label}",
                    arguments = listOf(navArgument("label") { type = NavType.StringType; nullable = true }),
                ) { entry ->
                    val id = requireNotNull(entry.arguments?.getString("id"))
                    val note = notes.find { it.id == id }
                    val defaultLabel = entry.arguments?.getString("label")
                    EditorScreen(
                        onDraw = { image -> nav.navigate("board/$id?image=$image") },
                        model = model,
                        images = state.visibleImages(id),
                        lastRemoved = state.images[id]?.lastOrNull { it.removed },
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
