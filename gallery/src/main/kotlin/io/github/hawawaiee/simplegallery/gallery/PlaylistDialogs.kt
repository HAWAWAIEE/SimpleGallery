package io.github.hawawaiee.simplegallery.gallery

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.hawawaiee.simplegallery.ui.GalleryIcon
import io.github.hawawaiee.simplegallery.ui.R as UiR

/** 고른 사진을 담을 모음을 고르거나 새로 만든다. */
@Composable
internal fun AddToPlaylistDialog(
    catalog: PhotoCatalog,
    onPick: (playlistId: Long) -> Unit,
    onCreate: (name: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val lists by catalog.playlists.collectAsStateWithLifecycle(initialValue = null)
    val named = lists.orEmpty().filter { it.playlist.name != null }
    var naming by rememberSaveable { mutableStateOf(false) }
    if (naming) {
        NameDialog(
            stringResource(R.string.new_playlist),
            stringResource(R.string.playlist_name),
            "",
            onCreate,
            onDismiss,
        )
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.add_to_playlist)) },
        text = {
            LazyColumn(Modifier.heightIn(max = 360.dp)) {
                item {
                    Row(
                        Modifier.fillMaxWidth().clickable { naming = true }.padding(vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        GalleryIcon(UiR.drawable.ic_add)
                        Text(stringResource(R.string.new_playlist), Modifier.padding(start = 12.dp))
                    }
                }
                items(named, key = { it.playlist.id }) {
                    Row(
                        Modifier.fillMaxWidth().clickable { onPick(it.playlist.id) }.padding(vertical = 14.dp),
                    ) {
                        Text(it.playlist.name.orEmpty(), Modifier.weight(1f))
                        Text(
                            stringResource(R.string.photo_count, it.photos.size),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onDismiss) { Text(stringResource(UiR.string.ui_cancel)) } },
    )
}

@Composable
internal fun NameDialog(
    title: String,
    label: String,
    initial: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(name, { name = it }, label = { Text(label) }, singleLine = true)
        },
        confirmButton = {
            TextButton({ onConfirm(name.trim()) }, enabled = name.isNotBlank()) {
                Text(stringResource(UiR.string.ui_confirm))
            }
        },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(UiR.string.ui_cancel)) } },
    )
}

@Composable
internal fun DeletePlaylistDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.delete_playlist)) },
        text = { Text(stringResource(R.string.delete_playlist_body)) },
        confirmButton = { TextButton(onConfirm) { Text(stringResource(R.string.delete_playlist)) } },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(UiR.string.ui_cancel)) } },
    )
}
