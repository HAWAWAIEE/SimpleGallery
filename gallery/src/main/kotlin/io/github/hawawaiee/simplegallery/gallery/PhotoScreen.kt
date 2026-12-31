package io.github.hawawaiee.simplegallery.gallery

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts.StartIntentSenderForResult
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.hawawaiee.simplegallery.media.MediaLibrary
import io.github.hawawaiee.simplegallery.media.PhotoId
import io.github.hawawaiee.simplegallery.media.PhotoList
import io.github.hawawaiee.simplegallery.ui.ActionIcon
import io.github.hawawaiee.simplegallery.ui.GalleryIcon
import io.github.hawawaiee.simplegallery.ui.Notice
import kotlinx.coroutines.launch
import io.github.hawawaiee.simplegallery.ui.R as UiR

/** 화면 이동 요청. 어떻게 이동할지는 앱이 정한다. */
public interface GalleryNavigator {
    public fun openCollection(source: PhotoSource)

    public fun openPhoto(source: PhotoSource, photo: PhotoId)

    public fun playSlideshow(source: PhotoSource, random: Boolean)

    public fun back()
}

/** 앨범이나 모음 하나의 사진 화면. */
@Composable
public fun CollectionScreen(source: PhotoSource, catalog: PhotoCatalog, navigator: GalleryNavigator) {
    PhotoScreen(source, catalog, navigator, onBack = navigator::back)
}

/** 사진 격자와 고르기, 재생을 묶은 화면. 전체 사진, 앨범, 모음이 모두 이것을 쓴다. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PhotoScreen(
    source: PhotoSource,
    catalog: PhotoCatalog,
    navigator: GalleryNavigator,
    onBack: (() -> Unit)? = null,
    bottomBar: @Composable () -> Unit = {},
) {
    val collection by remember(source) { catalog.collection(source) }.collectAsStateWithLifecycle(initialValue = null)
    val selection = viewModel<Selection>(key = "selection-$source")
    val photos = collection?.photos
    val hasPhotos = photos != null && photos.size > 0
    val isPlaylist = source.kind == PhotoSource.Kind.PLAYLIST

    BackHandler(selection.active) { selection.clear() }

    Scaffold(
        topBar = {
            if (selection.active && photos != null) {
                SelectionTopBar(photos, source, selection, catalog)
            } else {
                TopAppBar(
                    title = { Text(titleOf(source, collection?.title.orEmpty())) },
                    navigationIcon = {
                        if (onBack != null) ActionIcon(UiR.drawable.ic_back, stringResource(UiR.string.ui_back), onBack)
                    },
                    actions = {
                        if (isPlaylist && !collection?.title.isNullOrEmpty()) {
                            PlaylistMenu(source.id, collection?.title.orEmpty(), catalog, navigator::back)
                        }
                    },
                )
            }
        },
        bottomBar = {
            if (selection.active && photos != null) {
                SelectionPlayBar(photos, selection, catalog, navigator)
            } else {
                bottomBar()
            }
        },
    ) { padding ->
        Column(Modifier.padding(padding)) {
            if (!selection.active && hasPhotos) {
                PlayButtons(
                    onRandom = { navigator.playSlideshow(source, random = true) },
                    onInOrder = { navigator.playSlideshow(source, random = false) },
                    Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                )
            }
            when {
                photos == null -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
                !hasPhotos && isPlaylist ->
                    Notice(stringResource(R.string.empty_playlist), body = stringResource(R.string.empty_playlist_body))
                !hasPhotos -> Notice(stringResource(R.string.empty_photos))
                else -> PhotoGrid(photos, selection, byMonth = !isPlaylist, { navigator.openPhoto(source, it) })
            }
        }
    }
}

@Composable
private fun titleOf(source: PhotoSource, name: String): String = when (source.kind) {
    PhotoSource.Kind.ALL -> stringResource(R.string.tab_photos)
    PhotoSource.Kind.ALBUM -> name.ifEmpty { stringResource(R.string.unnamed_album) }
    PhotoSource.Kind.PLAYLIST -> name.ifEmpty { stringResource(R.string.recent_selection) }
}

@Composable
private fun PlayButtons(onRandom: () -> Unit, onInOrder: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onRandom, Modifier.weight(1f)) {
            GalleryIcon(UiR.drawable.ic_shuffle)
            Text(stringResource(R.string.play_random), Modifier.padding(start = 8.dp))
        }
        FilledTonalButton(onInOrder, Modifier.weight(1f)) {
            GalleryIcon(UiR.drawable.ic_play)
            Text(stringResource(R.string.play_in_order), Modifier.padding(start = 8.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SelectionTopBar(photos: PhotoList, source: PhotoSource, selection: Selection, catalog: PhotoCatalog) {
    val scope = rememberCoroutineScope()
    var adding by rememberSaveable { mutableStateOf(false) }
    val trash = rememberLauncherForActivityResult(StartIntentSenderForResult()) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) selection.clear()
    }
    TopAppBar(
        title = { Text(stringResource(R.string.selected_count, selection.size)) },
        navigationIcon = {
            ActionIcon(UiR.drawable.ic_close, stringResource(R.string.clear_selection), selection::clear)
        },
        actions = {
            ActionIcon(UiR.drawable.ic_select_all, stringResource(R.string.select_all), { selection.selectAll(photos) })
            ActionIcon(UiR.drawable.ic_add, stringResource(R.string.add_to_playlist), { adding = true })
            if (source.kind == PhotoSource.Kind.PLAYLIST) {
                ActionIcon(
                    UiR.drawable.ic_remove,
                    stringResource(R.string.remove_from_playlist),
                    {
                        val ids = selection.idsIn(photos)
                        scope.launch { catalog.playlistStore.removePhotos(source.id, ids) }
                    },
                )
            } else {
                ActionIcon(
                    UiR.drawable.ic_delete,
                    stringResource(R.string.move_to_trash),
                    {
                        val request = catalog.library.trashRequest(selection.idsIn(photos))
                        trash.launch(IntentSenderRequest.Builder(request).build())
                    },
                    enabled = selection.size <= MediaLibrary.MAX_TRASH_BATCH,
                )
            }
        },
    )
    if (adding) {
        fun finish(save: suspend (LongArray) -> Unit) {
            val ids = selection.idsIn(photos)
            adding = false
            scope.launch {
                save(ids)
                selection.clear()
            }
        }
        AddToPlaylistDialog(
            catalog,
            onPick = { id -> finish { catalog.playlistStore.addPhotos(id, it) } },
            onCreate = { name -> finish { catalog.playlistStore.create(name, it) } },
            onDismiss = { adding = false },
        )
    }
}

@Composable
private fun SelectionPlayBar(
    photos: PhotoList,
    selection: Selection,
    catalog: PhotoCatalog,
    navigator: GalleryNavigator,
) {
    val scope = rememberCoroutineScope()
    fun play(random: Boolean) {
        val ids = selection.idsIn(photos)
        scope.launch {
            val id = catalog.playlistStore.saveRecentSelection(ids)
            navigator.playSlideshow(PhotoSource(PhotoSource.Kind.PLAYLIST, id), random)
        }
    }
    Surface(tonalElevation = 3.dp) {
        PlayButtons({ play(true) }, { play(false) }, Modifier.navigationBarsPadding().padding(12.dp))
    }
}

@Composable
private fun PlaylistMenu(id: Long, name: String, catalog: PhotoCatalog, onDeleted: () -> Unit) {
    val scope = rememberCoroutineScope()
    var renaming by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    ActionIcon(UiR.drawable.ic_edit, stringResource(R.string.rename_playlist), { renaming = true })
    ActionIcon(UiR.drawable.ic_delete, stringResource(R.string.delete_playlist), { deleting = true })
    if (renaming) {
        NameDialog(
            stringResource(R.string.rename_playlist),
            name,
            onConfirm = {
                renaming = false
                scope.launch { catalog.playlistStore.rename(id, it) }
            },
            onDismiss = { renaming = false },
        )
    }
    if (deleting) {
        DeletePlaylistDialog(
            onConfirm = {
                deleting = false
                scope.launch {
                    catalog.playlistStore.delete(id)
                    onDeleted()
                }
            },
            onDismiss = { deleting = false },
        )
    }
}
