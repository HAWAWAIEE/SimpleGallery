package io.github.hawawaiee.simplegallery.gallery

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Scaffold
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
import io.github.hawawaiee.simplegallery.media.PhotoId
import io.github.hawawaiee.simplegallery.ui.ActionIcon
import io.github.hawawaiee.simplegallery.ui.GalleryIcon
import io.github.hawawaiee.simplegallery.ui.MenuEntry
import io.github.hawawaiee.simplegallery.ui.Notice
import kotlinx.coroutines.launch
import io.github.hawawaiee.simplegallery.ui.R as UiR

/** 화면 이동 요청. 어떻게 이동할지는 앱이 정한다. */
public interface GalleryNavigator {
    public fun openCollection(source: PhotoSource)

    public fun openPhoto(source: PhotoSource, photo: PhotoId)

    public fun playSlideshow(source: PhotoSource, random: Boolean)

    public fun openTrash()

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
    val density by catalog.gridDensity.density.collectAsStateWithLifecycle(initialValue = GridDensity.MEDIUM)
    val hasPhotos = photos != null && photos.size > 0
    val isPlaylist = source.kind == PhotoSource.Kind.PLAYLIST

    BackHandler(selection.active) { selection.clear() }

    Scaffold(
        topBar = {
            if (selection.active && photos != null) {
                SelectionTopBar(photos, selection)
            } else {
                TopAppBar(
                    title = { Text(titleOf(source, collection?.title.orEmpty())) },
                    navigationIcon = {
                        if (onBack != null) ActionIcon(UiR.drawable.ic_back, stringResource(UiR.string.ui_back), onBack)
                    },
                    actions = {
                        if (source.kind == PhotoSource.Kind.ALL) {
                            val select = MenuEntry(stringResource(R.string.select_photos), hasPhotos, selection::begin)
                            GalleryMenu(listOf(select), navigator)
                        }
                        if (isPlaylist && !collection?.title.isNullOrEmpty()) {
                            PlaylistMenu(source.id, collection?.title.orEmpty(), catalog, navigator::back)
                        }
                    },
                )
            }
        },
        bottomBar = {
            if (selection.active && photos != null) {
                PhotoSelectionBar(source, collection?.folder, photos, selection, catalog, navigator)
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
                else -> PhotoGrid(
                    photos,
                    selection,
                    byDate = !isPlaylist,
                    density,
                    catalog.gridDensity::set,
                    onOpen = { navigator.openPhoto(source, it) },
                )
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
            stringResource(R.string.playlist_name),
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
