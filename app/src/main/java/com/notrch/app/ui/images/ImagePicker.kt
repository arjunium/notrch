package com.notrch.app.ui.images

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.notrch.app.NotesViewModel
import com.notrch.app.R
import com.notrch.app.data.Note
import com.notrch.app.ui.ActionIcon
import com.notrch.app.ui.theme.glass
import java.util.UUID

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun ImagePicker(model: NotesViewModel, note: Note, labels: Set<String>) {
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    val state by model.state.collectAsStateWithLifecycle()
    var open by rememberSaveable { mutableStateOf(false) }
    var capture by rememberSaveable { mutableStateOf<String?>(null) }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia()) { uris ->
        model.importImages(note, labels, uris, null)
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        val id = capture ?: return@rememberLauncherForActivityResult
        capture = null
        if (success) model.importImages(note, labels, listOf(model.imageStorage.captureUri(id)), id)
        else model.imageStorage.discardCapture(id)
    }
    fun launch(action: () -> Unit) {
        open = false
        try {
            action()
        } catch (_: RuntimeException) {
            capture?.let(model.imageStorage::discardCapture)
            capture = null
            Toast.makeText(context, R.string.unavailable_source, Toast.LENGTH_LONG).show()
        }
    }
    ActionIcon(R.drawable.photo, R.string.add_image) {
        focus.clearFocus()
        open = true
    }
    if (open) {
        ModalBottomSheet(onDismissRequest = { open = false }, containerColor = Color.Transparent, dragHandle = null) {
            Column(
                Modifier.fillMaxWidth().glass(MaterialTheme.shapes.extraLarge, MaterialTheme.colorScheme.surface.copy(0.9f))
                    .padding(vertical = 16.dp),
            ) {
                SourceRow(R.drawable.photo, R.string.choose_images) {
                    launch { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                }
                SourceRow(R.drawable.camera, R.string.take_photo) {
                    launch {
                        val id = UUID.randomUUID().toString()
                        capture = id
                        camera.launch(model.imageStorage.captureUri(id))
                    }
                }
            }
        }
    }
    if (state.importing == note.id) {
        Dialog(onDismissRequest = {}) {
            Surface(shape = MaterialTheme.shapes.large) {
                Row(Modifier.padding(24.dp), verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator()
                    Text(stringResource(R.string.importing_images), Modifier.padding(start = 16.dp))
                }
            }
        }
    }
    LaunchedEffect(state.importError) {
        if (state.importError) {
            Toast.makeText(context, R.string.image_import_failed, Toast.LENGTH_LONG).show()
            model.clearImportError()
        }
    }
}

@Composable
private fun SourceRow(icon: Int, title: Int, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 24.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(icon), null)
        Text(stringResource(title), Modifier.padding(start = 16.dp))
    }
}
